#!/usr/bin/env python3
"""Write the URLs of a deployed lab's sitemap to a text file, one URL per line."""
import argparse
from pathlib import Path
from urllib.parse import urlsplit, urlunsplit
import xml.etree.ElementTree as ET


def targets(sitemap, default_query=''):
    urls = []
    for loc in ET.fromstring(sitemap).findall('{*}url/{*}loc'):
        source = urlsplit((loc.text or '').strip())
        if source.scheme not in ('http', 'https') or not source.netloc:
            raise ValueError('Sitemap entry must be an HTTP(S) URL')
        urls.append(urlunsplit((source.scheme, source.netloc, source.path, source.query or default_query, '')))
    if not urls:
        raise ValueError('Sitemap contains no target URLs')
    return urls


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--sitemap', required=True, type=Path)
    parser.add_argument('--output', required=True, type=Path)
    parser.add_argument('--default-query', default='', help='query added to URLs without one, such as id=1')
    args = parser.parse_args()
    try:
        urls = targets(args.sitemap.read_bytes(), args.default_query)
        args.output.parent.mkdir(parents=True, exist_ok=True)
        args.output.write_text('\n'.join(urls) + '\n', encoding='utf-8')
    except (ValueError, OSError, ET.ParseError) as error:
        parser.exit(1, str(error) + '\n')
    print(f'{len(urls)} target URLs')


if __name__ == '__main__':
    main()
