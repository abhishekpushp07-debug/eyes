import json
import tempfile
import unittest
from contextlib import redirect_stderr, redirect_stdout
from io import StringIO
from pathlib import Path
from unittest.mock import patch

from loc_report import (
    approved_file, cleaned, functions, inventory, main, missed_when_lines, sources, supertypes, when_arrows,
)


class LocReportTest(unittest.TestCase):
    def test_strings_and_nested_comments_leave_real_structure(self):
        sample = 'fun example() {\n/* } /* { */ } */ val s = """}"""\n// }\n}\n'
        self.assertEqual([("example", 1, 4)], list(functions(cleaned(sample))))
        self.assertIsNone(missed_when_lines(None))

    def test_template_literals_do_not_extend_functions(self):
        sample = (
            'class Example {\n'
            '    fun decorate() {\n'
            '        val prefix = """"note":"ok","""\n'
            '        val rows = items.map { "{${prefix}${it.removePrefix("{")}" }\n'
            '    }\n'
            '    fun next() = Unit\n'
            '}\n'
        )
        self.assertEqual([("decorate", 2, 4), ("next", 6, 1)], list(functions(cleaned(sample))))

    def test_raw_template_skips_nested_strings_comments_and_lambda_braces(self):
        sample = (
            'fun render() {\n'
            '    val text = """${items.map { /* } */ "${it.removePrefix("""{""")}" }}"""\n'
            '    done()\n'
            '}\n'
        )
        result = cleaned(sample)
        self.assertEqual(len(sample), len(result))
        self.assertEqual("    val text =", result.splitlines()[1].rstrip())
        self.assertEqual([("render", 1, 4)], list(functions(result)))

    def test_exclusions_and_thresholds(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            item = "a/src/main/kotlin/Example.kt"
            path = root / item
            path.parent.mkdir(parents=True)
            path.write_text("public interface Port {}\nclass Real : Port {}\nfun long() {\n" + "ping()\n" * 300 + "}\n")
            report = inventory(root, [item], set())
            self.assertEqual({"Port": ["Real"]}, report["single_implementation_candidates"])
            self.assertEqual([[item, 304]], report["files_over_300"])
            self.assertEqual([[item, "long", 3, 302]], report["block_functions_over_60"])
            self.assertEqual({}, inventory(root, [item], {"Port"})["single_implementation_candidates"])

    def test_long_expression_with_lambda_does_not_consume_next_declaration(self):
        source = "fun route() =\n    rows.map {\n" + "        tick()\n" * 60 + "    }\n    .toList()\nfun stop() = Unit\n"
        self.assertEqual([("route", 1, 64), ("stop", 65, 1)], list(functions(cleaned(source))))

    def test_overloaded_extensions_report_the_member_once_instead_of_the_receiver(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            path = "a/src/main/kotlin/References.kt"
            (root / path).parent.mkdir(parents=True)
            (root / path).write_text("public fun Page.ref(row: Int) = row\npublic fun Page.ref(line: Long) = line")
            self.assertEqual([[path, "ref"]], inventory(root, [path], set())["unused_public_candidates"])

    def test_functional_interface_is_named_even_when_another_module_declares_an_interface(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            port = "lib/src/main/kotlin/Port.kt"
            client = "app/src/main/kotlin/Client.kt"
            files = {port: "public fun interface Port { fun read(): Int }",
                     client: "internal interface Other {}"}
            for name, code in files.items():
                (root / name).parent.mkdir(parents=True)
                (root / name).write_text(code)
            self.assertEqual([[port, "Port"]], inventory(root, files, set())["unused_public_candidates"])
            (root / client).write_text("internal val client = Port { 42 }")
            self.assertEqual([], inventory(root, files, set())["unused_public_candidates"])

    def test_abstract_types_and_operator_members_keep_their_declared_names(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            path = "lib/src/main/kotlin/Group.kt"
            (root / path).parent.mkdir(parents=True)
            (root / path).write_text("public abstract class Group<T> { "
                                     "public abstract operator fun get(key: Int): T }")
            self.assertEqual([[path, "Group"], [path, "get"]],
                             inventory(root, [path], set())["unused_public_candidates"])

    def test_benchmark_and_flavor_callers_do_not_disappear(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            files = {"lib/src/main/kotlin/Port.kt": "public class Port\npublic class Readout",
                     "app/src/hub/kotlin/Caller.kt": "val host = Port()",
                     "perf/src/benchmark/kotlin/Measure.kt": "val result = Readout()"}
            for name, body in files.items():
                path = root / name
                path.parent.mkdir(parents=True)
                path.write_text(body)
            data = inventory(root, files, set())
            self.assertEqual([], data["unused_public_candidates"])
            self.assertEqual({"app": 1, "lib": 2}, data["production_lines_by_module"])
            self.assertEqual(1, data["lines_by_module"]["perf"])

    def test_projected_generic_receiver_preserves_public_function_name_and_length(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            name = "chat/src/main/kotlin/Replies.kt"
            path = root / name
            path.parent.mkdir(parents=True)
            body = "public fun SessionPhoneHost<*, *, PhotoServices>.reply(value: String) {\n"
            path.write_text(body + "    send(value)\n" * 60 + "}\n")
            result = inventory(root, [name], set())
            self.assertEqual([[name, "reply", 1, 62]], result["block_functions_over_60"])
            self.assertEqual([[name, "reply"]], result["unused_public_candidates"])

    def test_coverage_follows_production_flavors_and_multiline_branch_bodies(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            files = []
            xml = []
            for flavor in ("main/hub", "solo", "release", "hubTest", "test"):
                file = flavor.split("/")[-1] + ".kt"
                relative = "app/src/" + flavor + "/kotlin/" + file
                files.append(relative)
                path = root / relative
                path.parent.mkdir(parents=True)
                path.write_text("package studio.app\nfun play() = when {\n"
                                "  open -> {\n    accept()\n  }\n  else -> reject()\n}\n")
                xml.append(f'<sourcefile name="{file}"><line nr="3" mi="0" ci="1"/>'
                           '<line nr="4" mi="1" ci="0"/><line nr="6" mi="2" ci="0"/></sourcefile>')
            report = root / "covered.xml"
            report.write_text('<report><package name="studio/app">' + "".join(xml) + '</package></report>')
            output = StringIO()
            with patch("subprocess.check_output", return_value=bytes(1).join(name.encode() for name in files)), \
                    patch("sys.argv", ["loc_report", "--root", str(root), "--coverage", report.name]), \
                    redirect_stdout(output):
                main()
            observed = json.loads(output.getvalue())["unexecuted_when_candidates"]
            self.assertEqual([[name, n] for name in files[:3] for n in (3, 6)], observed)

    def test_when_arrows_exclude_comments_literals_and_lambda_bodies(self):
        code = cleaned(
            'fun render() = when (next(items.map { x -> x })) {\n'
            '    0 -> { view { model -> name(model) } }\n'
            '    1 -> when {\n'
            '        ready() -> "->" // branch\n'
            '        else -> "wait"\n'
            '    }\n'
            '    else -> finish()\n'
            '}\n'
            'fun map() = items.map { x -> x }\n'
        )
        self.assertEqual([2, 3, 4, 5, 7], list(when_arrows(code)))

    def test_coverage_distinguishes_missed_from_partially_covered_lines(self):
        with tempfile.TemporaryDirectory() as temporary:
            report = Path(temporary) / "coverage.xml"
            report.write_text(
                '<report><package name="studio"><sourcefile name="A.kt">'
                '<line nr="1" mi="3" ci="1"/><line nr="2" mi="1" ci="0"/>'
                '<line nr="3" mi="0" ci="0"/></sourcefile></package></report>',
                encoding="utf-8",
            )
            self.assertEqual([("studio", "A.kt", 2)], missed_when_lines(report))

    def test_constructor_fields_and_generic_arguments_are_not_supertypes(self):
        raw = (
            "public interface Port {}\n"
            "class User(private val port: Port) {}\n"
            "class Generic<T : Port>(val value: T)\n"
            "class Real(val port: Port, val active: Boolean = value < limit) : Base<Port>(),\n studio.Api, Port by port {}\n"
        )
        self.assertEqual([("Real", "Base"), ("Real", "Api"), ("Real", "Port")], list(supertypes(cleaned(raw))))

    def test_source_inventory_and_coverage_skip_links_missing_files_and_outside_paths(self):
        with tempfile.TemporaryDirectory() as temporary:
            base = Path(temporary)
            root = base / "project"
            folder = root / "a/src/main/kotlin"
            folder.mkdir(parents=True)
            excluded = root / "Builders"
            excluded.mkdir()
            content = excluded / "X.kt"
            content.write_text("public fun localOnly() {}", encoding="utf-8")
            other = base / "other.kt"
            other.write_text("public fun outside() {}", encoding="utf-8")
            (folder / "File.kt").symlink_to(content)
            (folder / "Tree").symlink_to(excluded, target_is_directory=True)
            files = [
                "Builders/X.kt", "a/src/main/kotlin/File.kt", "a/src/main/kotlin/Tree/X.kt",
                "a/src/main/kotlin/Missing.kt", "../other.kt", str(other),
            ]
            self.assertEqual([], list(sources(root, files)))
            self.assertEqual([], inventory(root, files, set())["unused_public_candidates"])
            self.assertIsNone(approved_file(root, "../other.kt"))

    def test_empty_coverage_cannot_report_zero_missed_branches(self):
        with tempfile.TemporaryDirectory() as temporary:
            report = Path(temporary) / "coverage.xml"
            args = ["loc_report.py", "--root", temporary, "--coverage", report.name]
            for xml in ("<report/>", '<report><package name="app"><sourcefile name="A.kt">'
                                     '<line nr="1" mi="0" ci="0"/></sourcefile></package></report>'):
                report.write_text(xml, encoding="utf-8")
                error = StringIO()
                with self.subTest(xml=xml), patch("subprocess.check_output", return_value=b""), \
                        patch("sys.argv", args), redirect_stderr(error), redirect_stdout(StringIO()):
                    with self.assertRaises(SystemExit) as failure:
                        main()
                    self.assertEqual(2, failure.exception.code)
                    self.assertIn("no executable lines", error.getvalue())

    def test_coverage_cli_reads_only_regular_project_paths(self):
        with tempfile.TemporaryDirectory() as temporary:
            base = Path(temporary)
            root = base / "project"
            root.mkdir()
            valid = root / "coverage.xml"
            valid.write_text('<report><package name="app"><sourcefile name="A.kt">'
                             '<line nr="1" mi="0" ci="1"/></sourcefile></package></report>', encoding="utf-8")
            (root / "alias.xml").symlink_to(valid)
            outside = base / "outside.xml"
            outside.write_bytes(valid.read_bytes())
            args = ["loc_report.py", "--root", str(root), "--coverage"]
            missing = b"app/src/main/kotlin/Removed.kt\0"
            with patch("loc_report.subprocess.check_output", return_value=missing):
                for name in ("coverage.xml", str(valid)):
                    output = StringIO()
                    with patch("sys.argv", args + [name]), redirect_stdout(output):
                        main()
                    self.assertEqual([], json.loads(output.getvalue())["unexecuted_when_candidates"])
                for name in ("../outside.xml", "alias.xml", str(outside)):
                    with patch("sys.argv", args + [name]), redirect_stderr(StringIO()):
                        with self.assertRaises(SystemExit):
                            main()


if __name__ == "__main__":
    unittest.main()
