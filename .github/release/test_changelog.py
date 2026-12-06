import unittest
import changelog

def entry(version, text="- Fixed the colour of home labels.", day="2026-11-23"):
    return f"## [{version}] - {day}\n\n### Fixed\n\n{text}\n"


class ChangelogTests(unittest.TestCase):
    def test_only_the_latest_real_section_can_match(self):
        for text in [entry("2.2.0"), entry("2.4.0") + entry("2.3.0"),
                     "> ## [2.3.0] - 2026-11-23\n> - Fixed the label.\n\n" + entry("2.2.0"),
                     entry("2.2.0", "- Fixed a home.\n\n```md\n" + entry("2.3.0") + "```")]:
            with self.subTest(text=text), self.assertRaisesRegex(ValueError, "requested 2.3.0, latest dated entry"):
                changelog.current_entry(text, "2.3.0")

    def test_duplicate_versions_order_dates_and_placeholders_fail(self):
        for text in [entry("2.3.0") * 2, entry("2.3.0") + entry("2.4.0"), entry("2.3.0", day="2026-02-30"),
                     entry("2.3.0", ""), entry("2.3.0", "- `config.yml`"), entry("2.3.0", "- To be confirmed."),
                     entry("2.3.0", "- Various bug fixes."), entry("2.3.0", "> - Fixed a home."),
                     "## 2.3.0\n- Fixed the issue."]:
            with self.subTest(text=text), self.assertRaises(ValueError):
                changelog.current_entry(text, "2.3.0")

    def test_unreleased_and_upgrade_references_do_not_hide_the_current_entry(self):
        body = changelog.current_entry("## [Unreleased]\n\n" + entry("2.4.0", "- Upgrade from 2.2.0 safely.")
                                       + entry("2.2.0"), "2.4.0")
        self.assertIn("Upgrade from 2.2.0", body)
        self.assertEqual(body.count("### Fixed"), 1)

    def test_spelling_in_visible_prose_including_links_and_historical_changes(self):
        for bad in ["Changed the color near `Color.BLUE`.", "Updated [behavior](https://example.com/colour).",
                    "The catalogue is labeled.", "Use https://example.com/colour to initialize the server.",
                    "Corrected the favroite item.", "The license was canceled."]:
            with self.subTest(bad=bad), self.assertRaisesRegex(ValueError, "UK English spelling"):
                changelog.current_entry(entry("2.4.0") + entry("2.2.0", "- " + bad), "2.4.0")

    def test_code_names_and_url_destinations_keep_their_original_spelling(self):
        text = ("- Changed the colour of [the label](https://example.com/color) using `Color.BLUE`.\n\n"
                "```java\ninitialize();\n```")
        self.assertIn("Color.BLUE", changelog.current_entry(entry("2.4.0", text), "2.4.0"))

    def test_dashes_in_prose_code_and_html_entities_fail(self):
        for dash in ["\u2014", "\u2013", "&mdash;", "&#8212;", "&#x2014;"]:
            with self.subTest(dash=dash), self.assertRaisesRegex(ValueError, "long dash"):
                changelog.checked_notes("2.4.0", f"- Updated the label `a{dash}b`.")

    def test_generated_and_custom_release_bodies_receive_the_same_checks(self):
        for body in ["### Bug fixes\n- Changed the color.", "- Updated player behavior.",
                     "## ServerTransferScreen 2.2.0\n- Updated the label.", "## **Release notes for v2.2.0**\n- Updated the label.",
                     "No changes."]:
            with self.subTest(body=body), self.assertRaises(ValueError):
                changelog.checked_notes("2.3.0", body)
        self.assertTrue(changelog.checked_notes("2.3.0", "- Updated the colour.").startswith("## ServerTransferScreen 2.3.0\n"))

    def test_date_or_heading_only_edits_do_not_satisfy_product_changes(self):
        with self.assertRaisesRegex(ValueError, "product code"):
            changelog.check_update(entry("2.2.0"), "### Added\n\n- Fixed the colour of home labels.")
        changelog.check_update(entry("2.2.0"), "- Fixed home labels on reconnect.")
