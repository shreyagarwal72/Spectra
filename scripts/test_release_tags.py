#!/usr/bin/env python3
import os
import sys
import unittest

sys.path.insert(0, os.path.dirname(__file__))
import release_tags as r

TAGS = ["v1.15.0", "v2.0", "v2.0.1", "v2.0.2", "v2.1", "v2.1.1"]


class ReleaseTags(unittest.TestCase):
    def test_beta_detection(self):
        self.assertFalse(r.is_beta("2.1"))
        self.assertFalse(r.is_beta("1.14.1"))
        self.assertTrue(r.is_beta("2.0.1"))
        self.assertTrue(r.is_beta("v2.1.3"))

    def test_stable_starts_from_previous_stable(self):
        self.assertEqual("v2.0", r.previous_tag("2.1", TAGS, stable_only=True))
        self.assertEqual("v2.1", r.previous_tag("3.0", TAGS, stable_only=True))

    def test_moved_own_tag_is_ignored(self):
        self.assertEqual("v2.0", r.previous_tag("2.1", TAGS, stable_only=True))  # v2.1 itself exists
        self.assertEqual("v2.1.1", r.previous_tag("2.1.2", TAGS, stable_only=False))
        self.assertEqual("v2.1", r.previous_tag("2.1.1", TAGS, stable_only=False))  # its own tag is skipped

    def test_beta_starts_from_previous_tag_of_any_kind(self):
        self.assertEqual("v2.0.2", r.previous_tag("2.0.3", TAGS, stable_only=False))

    def test_betas_between_stables(self):
        notes = ["2.0.1", "2.0.2", "2.1.1", "1.15.0", "2.0", "2.1"]
        self.assertEqual(["2.0.1", "2.0.2"], r.betas_between("2.1", TAGS, notes))  # not 2.1.1: it is for 2.2

    def test_next_major_picks_up_last_minor_betas(self):
        tags = ["v2.9", "v2.9.1", "v3.0"]
        self.assertEqual(["2.9.1"], r.betas_between("3.0", tags, ["2.9.1", "2.8.1"]))

    def test_beta_release_combines_nothing(self):
        self.assertEqual([], r.betas_between("2.1.1", TAGS, ["2.0.1"]))

    def test_no_previous_stable(self):
        self.assertEqual(["2.0.1"], r.betas_between("2.1", [], ["2.0.1"]))


if __name__ == "__main__":
    unittest.main()
