import os
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest

SCRIPT = Path(__file__).resolve().parents[1] / 'scripts' / 'sitemap_to_targets.py'
SITEMAP = '''<?xml version="1.0" encoding="UTF-8"?>
<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">
  <url><loc>
    http://127.0.0.1:80/VulnerableApp/lab/LEVEL_1
  </loc></url>
  <url><loc>http://127.0.0.1/VulnerableApp-php/lab/LEVEL_2?search=two&amp;other=3</loc></url>
  <url><loc>https://lab.example:8443/native-name#part</loc></url>
</urlset>'''


class SitemapToTargetsTest(unittest.TestCase):
    def setUp(self):
        directory = tempfile.TemporaryDirectory()
        self.addCleanup(directory.cleanup)
        self.source = Path(directory.name) / 'sitemap.xml'
        self.output = Path(directory.name) / 'artifacts' / 'targets.txt'

    def run_script(self, sitemap, *options, python_options=(), env=None):
        self.source.write_text(sitemap, encoding='utf-8')
        return subprocess.run([sys.executable, *python_options, str(SCRIPT), '--sitemap', str(self.source),
                               '--output', str(self.output), *options], capture_output=True, text=True, env=env)

    def test_urls_keep_their_origin_path_and_query(self):
        result = self.run_script(SITEMAP)
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertEqual(result.stdout, '3 target URLs\n')
        self.assertEqual(self.output.read_text(encoding='utf-8'),
                         'http://127.0.0.1:80/VulnerableApp/lab/LEVEL_1\n'
                         'http://127.0.0.1/VulnerableApp-php/lab/LEVEL_2?search=two&other=3\n'
                         'https://lab.example:8443/native-name\n')

    def test_default_query_is_only_added_to_urls_without_one(self):
        result = self.run_script(SITEMAP, '--default-query', 'id=1')
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertEqual(self.output.read_text(encoding='utf-8').splitlines(), [
            'http://127.0.0.1:80/VulnerableApp/lab/LEVEL_1?id=1',
            'http://127.0.0.1/VulnerableApp-php/lab/LEVEL_2?search=two&other=3',
            'https://lab.example:8443/native-name?id=1'])

    def test_targets_are_utf8_under_an_ascii_locale(self):
        result = self.run_script('<urlset><url><loc>http://h/café</loc></url></urlset>',
                                 python_options=['-X', 'utf8=0'],
                                 env=dict(os.environ, LC_ALL='C', PYTHONCOERCECLOCALE='0'))
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertEqual(self.output.read_text(encoding='utf-8'), 'http://h/café\n')

    def test_invalid_or_empty_sitemap_fails_without_output(self):
        for sitemap, message in [
                ('not XML', 'syntax error'),
                ('<html>failed</html>', 'Sitemap contains no target URLs'),
                ('<urlset/>', 'Sitemap contains no target URLs'),
                ('<urlset><url><loc/></url></urlset>', 'Sitemap entry must be an HTTP(S) URL'),
                ('<urlset><url><loc>/VulnerableApp/lab</loc></url></urlset>', 'Sitemap entry must be an HTTP(S) URL')]:
            with self.subTest(sitemap=sitemap):
                result = self.run_script(sitemap)
                self.assertEqual(result.returncode, 1)
                self.assertIn(message, result.stderr)
                self.assertFalse(self.output.exists())


if __name__ == '__main__':
    unittest.main()
