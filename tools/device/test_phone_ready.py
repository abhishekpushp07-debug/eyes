"""Exercise the USB and package guards with simulated command replies only."""

import contextlib
import io
import os
import subprocess
import sys
import unittest
from unittest.mock import Mock, call, patch

if __package__:
    from . import phone_ready as phone
else:
    import phone_ready as phone


APP = "studio.app.phonecheck"
SERIAL = "PRIVATE_PHONE"
DEVICE = f"{SERIAL}  device product:test model:PRIVATE_MODEL transport_id:27"
HEADER = "List of devices attached\n"
DETAILS = f"  Package [{APP}] (232):\n    pkgFlags=[ HAS_CODE DEBUGGABLE ]"
LAUNCHER = f"{APP}/studio.app.StudioActivity"
USER = "231"
OTHER_USER = "232"
USB = {
    ("devices", "-l"): HEADER + DEVICE,
    ("-d", "get-serialno"): SERIAL,
    ("-t", "27", "shell", "getprop", "ro.kernel.qemu"): "",
    ("-t", "27", "shell", "getprop", "ro.boot.qemu"): "0",
    ("-t", "27", "shell", "getprop", "ro.product.cpu.abilist"): "arm64-v8a,armeabi-v7a",
}
WHO = ("-t", "27", "shell", "am", "get-current-user")
DUMP = ("-t", "27", "shell", "dumpsys", "package", APP)
RESOLVE = ("-t", "27", "shell", "cmd", "package", "resolve-activity", "--brief", "--user", USER, "-a",
           "android.intent.action.MAIN", "-c", "android.intent.category.LAUNCHER", APP)
VERIFY = [DUMP, WHO, RESOLVE]
PREFLIGHT = [*USB, WHO, *VERIFY]


class PhoneReady(unittest.TestCase):
    def setUp(self):
        serial = patch.dict(os.environ, {"ANDROID_SERIAL": ""})
        serial.start()
        self.addCleanup(serial.stop)

    def test_only_one_authorized_usb_transport(self):
        for row in ("", DEVICE + "\nOTHER device transport_id:30", DEVICE + "\nOTHER offline transport_id:30",
                    DEVICE.replace(" device ", " offline "), DEVICE.replace(" device ", " unauthorized "),
                    DEVICE.split(" transport_id:")[0], DEVICE + " transport_id:30", DEVICE + "x",
                    DEVICE.replace(":27", ":0"), DEVICE.replace(SERIAL, "emulator-5554"),
                    DEVICE.replace(SERIAL, "192.0.2.10:5555")):
            run = Mock(return_value=HEADER + row)
            with self.subTest(row=row):
                with self.assertRaises(RuntimeError) as error:
                    phone.select_phone(run)
                run.assert_called_once_with("devices", "-l")
                self.assertNotIn("PRIVATE", str(error.exception))

    def test_wrong_usb_identity_emulation_and_unsupported_cpu(self):
        for replies in (["OTHER"], [SERIAL, "1"], [SERIAL, "", "1"], [SERIAL, "0", "0", "x86_64"]):
            run = Mock(side_effect=[HEADER + DEVICE, *replies])
            with self.subTest(replies=replies):
                with self.assertRaises(RuntimeError) as error:
                    phone.select_phone(run)
                self.assertNotIn("PRIVATE", str(error.exception))

    def test_requires_exact_test_package_and_debug_flag(self):
        for dump in ("", DETAILS.replace(APP, APP + ".other"), DETAILS + "\nPackage [PRIVATE]",
                     DETAILS.replace("DEBUGGABLE", "NOT_DEBUGGABLE"), DETAILS.replace("pkgFlags", "privateFlags")):
            adb = Mock(return_value=dump)
            with self.subTest(dump=dump):
                with self.assertRaises(RuntimeError) as error:
                    phone.check_install(adb, USER)
                adb.assert_called_once_with("shell", "dumpsys", "package", APP)
                self.assertNotIn("PRIVATE", str(error.exception))

    def test_requires_matching_launcher(self):
        for activity in ("", "PRIVATE/" + LAUNCHER, APP + "/studio.app.OtherActivity", LAUNCHER + ".other"):
            with self.subTest(activity=activity):
                with self.assertRaises(RuntimeError) as error:
                    phone.check_install(Mock(side_effect=[DETAILS, USER, activity]), USER)
                self.assertNotIn("PRIVATE", str(error.exception))
        phone.check_install(Mock(side_effect=[DETAILS.replace("pkgFlags", "flags"), "0", LAUNCHER]), "0")

    def run_cli(self, args, expected, *, users=(USER, USER, USER), choice="", refused=False):
        profiles = iter(users)
        reads = {**USB, DUMP: DETAILS, RESOLVE: "priority=0\n" + LAUNCHER}
        run = Mock(side_effect=lambda *cmd: next(profiles) if cmd == WHO else reads[cmd])
        output = io.StringIO()
        with patch.object(sys, "argv", ["phone_ready.py", *args]), \
                patch.object(phone, "find_adb", return_value="fake"), \
                patch.object(phone, "adb_command", return_value=run), patch("builtins.input", return_value=choice), \
                patch.object(phone, "robot", return_value=37) as robot, \
                patch.object(phone, "strict_starts", return_value=[172] * 10) as starts, \
                contextlib.redirect_stdout(output), contextlib.redirect_stderr(output):
            if refused:
                with self.assertRaises(RuntimeError) as error:
                    phone.main()
                print(error.exception)
            else:
                phone.main()
        if refused or not choice:
            starts.assert_not_called()
            robot.assert_not_called()
        else:
            selected, other = (starts, robot) if choice == "1" else (robot, starts)
            other.assert_not_called()
            selected.assert_called_once()
            adb, package, user = selected.call_args.args
            self.assertEqual((APP, USER), (package, user))
            self.assertEqual(USER, adb("shell", "am", "get-current-user"))
            self.assertIn("10/10" if choice == "1" else "EPISODE_ENDED", output.getvalue())
        self.assertEqual(run.call_args_list, [call(*cmd) for cmd in expected])
        for identifier in ("PRIVATE", USER, OTHER_USER):
            self.assertNotIn(identifier, output.getvalue())

    def test_default_and_cancel_are_read_only_and_private(self):
        self.run_cli([], PREFLIGHT)
        self.run_cli(["--guide"], PREFLIGHT)

    def test_selected_serial_must_match_before_any_device_command(self):
        os.environ["ANDROID_SERIAL"] = SERIAL + "_OTHER"
        self.run_cli(["--robot"], [("devices", "-l")], refused=True)
        os.environ["ANDROID_SERIAL"] = SERIAL
        self.run_cli([], PREFLIGHT)

    def test_invalid_user_stops_before_inspecting_the_app(self):
        for value in ("", "-1", "all", "01", "21475", "１２", "1\n2", "PRIVATE_PROFILE"):
            with self.subTest(value=value):
                self.run_cli(["--starts"], [*USB, WHO], users=[value], refused=True)

    def test_switch_before_resolving_launcher_stops_preflight(self):
        self.run_cli(["--starts"], [*USB, WHO, DUMP, WHO], users=[USER, OTHER_USER], refused=True)

    def test_switch_during_guide_cannot_retarget_either_check(self):
        for choice in ("1", "2"):
            with self.subTest(choice=choice):
                self.run_cli(["--guide"], [*PREFLIGHT, DUMP, WHO],
                             users=[USER, USER, OTHER_USER], choice=choice, refused=True)

    def test_guide_runs_only_the_chosen_check_on_the_pinned_transport(self):
        for choice in ("1", "2"):
            with self.subTest(choice=choice):
                self.run_cli(["--guide"], [*PREFLIGHT, *VERIFY, WHO], users=[USER] * 4, choice=choice)

    def test_never_expand_short_flags_into_actions(self):
        for option in ("--r", "--s"):
            with self.subTest(option=option):
                with patch.object(sys, "argv", ["phone_ready.py", option]), \
                        patch.object(phone, "find_adb", side_effect=AssertionError("Unexpected USB access")), \
                        contextlib.redirect_stderr(io.StringIO()), self.assertRaises(SystemExit) as error:
                    phone.main()
                self.assertEqual(error.exception.code, 2)

    def test_adb_errors_never_echo_device_data(self):
        for failure in (OSError(SERIAL), subprocess.TimeoutExpired(SERIAL, 60),
                        subprocess.CompletedProcess([], 1, b"PRIVATE_STDOUT", b"PRIVATE_STDERR")):
            with self.subTest(failure=failure):
                with patch.object(subprocess, "run", side_effect=[failure]), \
                        self.assertRaises(RuntimeError) as error:
                    phone.adb_command("fake")("devices", "-l")
                self.assertNotIn("PRIVATE", str(error.exception))

    def test_a_command_ends_after_a_minute_and_an_installation_later(self):
        for seconds in ((), (600,)):
            with patch.object(subprocess, "run", return_value=subprocess.CompletedProcess([], 0, b" yes\n")) as run:
                self.assertEqual("yes", phone.adb_command("fake", *seconds)("devices"))
            run.assert_called_once_with(["fake", "devices"], capture_output=True, timeout=(*seconds, 60)[0])


if __name__ == "__main__":
    unittest.main()
