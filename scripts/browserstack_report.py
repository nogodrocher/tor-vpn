#!/usr/bin/env python3
"""Utilities for generating, tagging, and validating BrowserStack JUnit reports."""

import argparse
import json
import os
import sys
import xml.etree.ElementTree as ET


def generate_junit(data, xml_path, device_name=None):
    """Build a JUnit XML file from BrowserStack session JSON."""
    root = ET.Element("testsuites")
    groups = (data.get("testcases") or {}).get("data") or []

    for group in groups:
        cls = group.get("class") or "Unknown"
        suite = ET.SubElement(root, "testsuite", name=cls)
        counts = {"tests": 0, "failures": 0, "errors": 0, "skipped": 0}
        for t in group.get("testcases") or []:
            status = t.get("status") or "unknown"
            case = ET.SubElement(suite, "testcase", classname=cls, name=t.get("name") or "unknown")
            log = t.get("instrumentation_log")
            details = f"Instrumentation log: {log}" if log else None
            counts["tests"] += 1
            if status == "passed":
                pass
            elif status == "failed":
                counts["failures"] += 1
                ET.SubElement(case, "failure", message="failed").text = details
            elif status in ("error", "timedout"):
                counts["errors"] += 1
                ET.SubElement(case, "error", message=status).text = details
            elif status == "skipped":
                counts["skipped"] += 1
                ET.SubElement(case, "skipped")
            else:
                counts["skipped"] += 1
                ET.SubElement(
                    case,
                    "skipped",
                    message=f"Not completed (status: {status}) when the report was generated",
                )
        for key, value in counts.items():
            suite.set(key, str(value))

    if not groups:
        # No test case data: record the session-level result so the failure is still visible.
        status = data.get("status") or "unknown"
        suite = ET.SubElement(
            root,
            "testsuite",
            name="BrowserStackSession",
            tests="1",
            failures="0",
            errors="0",
            skipped="0",
        )
        case = ET.SubElement(suite, "testcase", classname="BrowserStackSession", name="session")
        if status not in ("passed", "success"):
            suite.set("errors", "1")
            reason = (
                data.get("reason")
                or (data.get("error") or {}).get("message")
                or "no details"
            )
            ET.SubElement(case, "error", message=f"Session status: {status}").text = reason

    if device_name:
        tag_tree(root, device_name)

    out_dir = os.path.dirname(xml_path)
    if out_dir:
        os.makedirs(out_dir, exist_ok=True)

    ET.ElementTree(root).write(xml_path, encoding="utf-8", xml_declaration=True)


def tag_tree(root, device_name):
    """Tag all testsuites and testcases in an ElementTree root with device_name."""
    if root.tag == "testsuite":
        suites = [root]
    elif root.tag == "testsuites":
        suites = root.findall("testsuite")
    else:
        suites = root.findall(".//testsuite")

    for suite in suites:
        if "name" in suite.attrib and not suite.attrib["name"].startswith(f"[{device_name}]"):
            suite.attrib["name"] = f"[{device_name}] {suite.attrib['name']}"

    for tc in root.findall(".//testcase"):
        if "classname" in tc.attrib and not tc.attrib["classname"].startswith(f"[{device_name}]"):
            tc.attrib["classname"] = f"[{device_name}] {tc.attrib['classname']}"
        elif "classname" not in tc.attrib:
            tc.attrib["classname"] = f"[{device_name}]"


def tag_xml_file(xml_path, device_name):
    """Tag an existing JUnit XML file with device_name."""
    try:
        tree = ET.parse(xml_path)
        root = tree.getroot()
        tag_tree(root, device_name)
        tree.write(xml_path, encoding="utf-8", xml_declaration=True)
    except Exception as e:
        print(f"Warning: Failed to tag XML with device name: {e}", file=sys.stderr)


def validate_xml_file(xml_path):
    """Return True if xml_path is a valid XML file, False otherwise."""
    try:
        ET.parse(xml_path)
        return True
    except Exception:
        return False


def main():
    parser = argparse.ArgumentParser(description="BrowserStack JUnit report helper.")
    subparsers = parser.add_subparsers(dest="command", required=True)

    # generate
    gen_parser = subparsers.add_parser("generate", help="Generate JUnit XML from session JSON.")
    gen_parser.add_argument("json_path", help="Path to session JSON file or '-' for stdin.")
    gen_parser.add_argument("xml_path", help="Path to output JUnit XML file.")
    gen_parser.add_argument(
        "--device",
        "-d",
        help="Device name to tag testsuites and testcases with.",
        default=None,
    )

    # tag
    tag_parser = subparsers.add_parser("tag", help="Tag existing JUnit XML with device name.")
    tag_parser.add_argument("xml_path", help="Path to JUnit XML file.")
    tag_parser.add_argument("device", help="Device name.")

    # validate
    val_parser = subparsers.add_parser("validate", help="Validate that a file is well-formed XML.")
    val_parser.add_argument("xml_path", help="Path to XML file.")

    args = parser.parse_args()

    if args.command == "generate":
        try:
            if args.json_path == "-":
                data = json.load(sys.stdin)
            else:
                with open(args.json_path, encoding="utf-8") as f:
                    data = json.load(f)
        except Exception as e:
            print(f"Warning: Cannot parse session JSON: {e}", file=sys.stderr)
            sys.exit(0)

        generate_junit(data, args.xml_path, args.device)

    elif args.command == "tag":
        tag_xml_file(args.xml_path, args.device)

    elif args.command == "validate":
        if not validate_xml_file(args.xml_path):
            sys.exit(1)


if __name__ == "__main__":
    main()
