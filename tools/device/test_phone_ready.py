"""Exercise the USB and package guards with simulated command replies only."""

import contextlib
import io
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
READS = {
    ("devices", "-l"): HEADER + DEVICE,
    ("-d", "get-serialno"): SERIAL,
    ("-t", "27", "shell", "getprop", "ro.kernel.qemu"): "",
    ("-t", "27", "shell", "getprop", "ro.boot.qemu"): "0",
    ("-t", "27", "shell", "getprop", "ro.product.cpu.abilist"): "arm64-v8a,armeabi-v7a",
    ("-t", "27", "shell", "dumpsys", "package", APP): DETAILS,
    ("-t", "27", "shell", "cmd", "package", "resolve-activity", "--brief", "-a",
     "android.intent.action.MAIN", "-c", "android.intent.category.LAUNCHER", APP): "priority=0\n" + LAUNCHER,
}


class PhoneReady(unittest.TestCase):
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
                    phone.check_install(adb)
                adb.assert_called_once_with("shell", "dumpsys", "package", APP)
                self.assertNotIn("PRIVATE", str(error.exception))

    def test_requires_matching_launcher(self):
        for activity in ("", "PRIVATE/" + LAUNCHER, APP + "/studio.app.OtherActivity", LAUNCHER + ".other"):
            with self.subTest(activity=activity):
                with self.assertRaises(RuntimeError) as error:
                    phone.check_install(Mock(side_effect=[DETAILS, activity]))
                self.assertNotIn("PRIVATE", str(error.exception))
        phone.check_install(Mock(side_effect=[DETAILS.replace("pkgFlags", "flags"), LAUNCHER]))

    def test_default_and_cancel_are_read_only_and_private(self):
        for args in ([], ["--guide"]):
            run = Mock(side_effect=lambda *args: READS[args])
            output = io.StringIO()
            with self.subTest(args=args), patch.object(sys, "argv", ["phone_ready.py", *args]), \
                    patch.object(phone, "find_adb", return_value="fake"), \
                    patch.object(phone, "adb_command", return_value=run), \
                    patch("builtins.input", return_value=""), patch.object(phone, "robot") as robot, \
                    patch.object(phone, "strict_starts") as starts, contextlib.redirect_stdout(output), \
                    contextlib.redirect_stderr(output):
                phone.main()
                self.assertEqual(run.call_args_list, [call(*args) for args in READS])
                starts.assert_not_called()
                robot.assert_not_called()
                self.assertNotIn("PRIVATE", output.getvalue())

    def test_guide_runs_only_the_chosen_check_on_the_pinned_transport(self):
        for answer in ("1", "2"):
            with self.subTest(answer=answer):
                events = []

                def observe(adb, package):
                    self.assertEqual(APP, package)
                    self.assertEqual("arm64-v8a,armeabi-v7a", adb("shell", "getprop", "ro.product.cpu.abilist"))
                    events.append(package)
                    return [172] * 10 if answer == "1" else 37

                with patch.object(sys, "argv", ["phone_ready.py", "--guide"]), \
                        patch.object(phone, "find_adb", return_value="fake"), \
                        patch.object(phone, "adb_command", return_value=lambda *args: READS[args]), \
                        patch("builtins.input", return_value=answer), \
                        patch.object(phone, "robot", side_effect=observe) as robot, \
                        patch.object(phone, "strict_starts", side_effect=observe) as starts, \
                        contextlib.redirect_stdout(io.StringIO()) as output:
                    phone.main()
                self.assertEqual([APP], events)
                self.assertEqual(answer == "1", starts.called)
                self.assertEqual(answer == "2", robot.called)
                self.assertIn("10/10" if answer == "1" else "EPISODE_ENDED", output.getvalue())
                self.assertNotIn(SERIAL, output.getvalue())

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


if __name__ == "__main__":
    unittest.main()
