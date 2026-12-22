import unittest

from release_version import LABEL, release_version


def release(version, code=None, **flags):
    return {
        "tag_name": "v" + version,
        "assets": [{"name": "RegistroBebe.apk", "label": None if code is None else LABEL + str(code)}],
        "draft": False,
        "prerelease": False,
        **flags,
    }


class ReleaseVersionTest(unittest.TestCase):
    def test_unlabeled_legacy_and_skipped_runs(self):
        self.assertEqual("0.1.20", release_version("0.1", 20, [release("0.1.19")]))
        self.assertEqual("0.1.23", release_version("0.1", 23, [release("0.1.20", 20)]))
        self.assertEqual("RegistroBebe.apk · compilación 20", LABEL + "20")

    def test_new_series_starts_at_zero_and_advances_only_for_published_versions(self):
        releases = [release("0.1.21", 21)]
        for series, code, name in [
            ("0.2", 24, "0.2.0"),
            ("1.0", 30, "1.0.0"),
            ("1.0", 34, "1.0.1"),
            ("1.1", 35, "1.1.0"),
            ("2.0", 40, "2.0.0"),
        ]:
            self.assertEqual(name, release_version(series, code, releases))
            releases.insert(0, release(name, code))
            self.assertEqual(name, release_version(series, code, releases))

    def test_uses_highest_stable_version_in_numeric_order(self):
        releases = [release("1.0.9", 49), release("2.0.0", 60, draft=True),
                    release("2.0.0-beta", 61, prerelease=True), release("1.0.10", 50)]
        self.assertEqual("1.0.11", release_version("1.0", 62, releases))

    def test_invalid_series_and_older_runs_do_not_publish(self):
        for series, code in [("01.0", 51), ("1.0.0", 51), ("1.-1", 51), ("1.0\n", 51),
                             ("0.1", 51), ("1.0", 49), ("1.1", 50), ("1.0", 2**31)]:
            with self.assertRaises(ValueError):
                release_version(series, code, [release("1.0.10", 50)])

    def test_invalid_previous_metadata_stops_the_release(self):
        for prior in [release("1.0.0"), release("1.0.0", 0), release("0.1.20", 19),
                      release("1.0.1", 30, assets=[]), release("1.0.2-beta", 31)]:
            with self.assertRaises(ValueError):
                release_version("1.0", 35, [prior])


if __name__ == "__main__":
    unittest.main()
