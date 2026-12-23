import unittest
from manifest import manifest
from plan import plan

GRADLE = 'versionCode 2495\n versionName "33.05"'
ENV = {'VERSION_NAME': '33.05-1', 'VERSION_CODE': '249501', 'INPUTS': 'x', 'UPSTREAM_CODE': '2495', 'NUMBER': '1'}


def run(previous=None, gradle=GRADLE, contains=True, force=False, commits=('a', 'b'), base='base'):
    return plan(previous, '33.05', base, gradle, contains, force, list(commits))


def published(result, previous=None, notes='- One\n- Two\n\nother'):
    env = {k.upper(): str(v) for k, v in result.items()}
    return manifest(previous, notes, 'https://host/tag', env)


class Test(unittest.TestCase):
    def test_first_build(self):
        r = run()
        self.assertEqual(('true', 249501, '33.05-1'), (r['build'], r['version_code'], r['version_name']))

    def test_nothing_changed(self):
        self.assertEqual('false', run(published(run()))['build'])

    def test_force_and_changed_branch_get_next_number(self):
        prev = published(run())
        self.assertEqual(249502, run(prev, force=True)['version_code'])
        self.assertEqual('33.05-2', run(prev, commits=('a', 'c'))['version_name'])

    def test_new_upstream_version_is_always_newer(self):
        r = run(published(run()), 'versionCode 2496\n versionName "33.06"', base='next')
        self.assertEqual((249601, '33.06-1'), (r['version_code'], r['version_name']))

    def test_no_downgrade(self):
        self.assertEqual('false', run(published(run()), 'versionCode 2489\n versionName "32.99"', force=True)['build'])

    def test_tag_without_branch_base(self):
        self.assertEqual('false', run(contains=False)['build'])

    def test_manifest(self):
        first = published(run())
        self.assertEqual(['One', 'Two'], first['33.05-1']['changelog'])
        self.assertEqual(['https://host/tag/SmartTube_custom_33.05-1_arm64-v8a.apk'], first['package']['downloadUrlList_arm64-v8a'])
        second = published(run(first, force=True), first, '')
        self.assertEqual({'package', '33.05-1', '33.05-2'}, set(second))
        self.assertTrue(all('versionCode' in v for k, v in second.items() if k != 'package'))


if __name__ == '__main__':
    unittest.main()
