"""Rebuild the daily LMS files from WHO Child Growth Standards using Python 3.10+."""
from math import exp
from pathlib import Path
from statistics import NormalDist
from urllib.request import urlopen
from xml.etree import ElementTree as ET
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[1]
OUTPUT = ROOT / 'app/src/main/resources/growth'
CACHE = ROOT / '.local/who'
SOURCES = {
    "wfa-girls": "https://cdn.who.int/media/docs/default-source/child-growth/child-growth-standards/indicators/weight-for-age/expanded-tables/wfa-girls-percentiles-expanded-tables.xlsx?sfvrsn=54cfa5e8_9",
    "wfa-boys": "https://cdn.who.int/media/docs/default-source/child-growth/child-growth-standards/indicators/weight-for-age/expanded-tables/wfa-boys-percentiles-expanded-tables.xlsx?sfvrsn=c2f79259_11",
    "lhfa-girls": "https://cdn.who.int/media/docs/default-source/child-growth/child-growth-standards/indicators/length-height-for-age/expandable-tables/lhfa-girls-percentiles-expanded-tables.xlsx?sfvrsn=478569a5_9",
    "lhfa-boys": "https://cdn.who.int/media/docs/default-source/child-growth/child-growth-standards/indicators/length-height-for-age/expandable-tables/lhfa-boys-percentiles-expanded-tables.xlsx?sfvrsn=bc36d818_9",
    "hcfa-girls": "https://cdn.who.int/media/docs/default-source/child-growth/child-growth-standards/indicators/head-circumference-for-age/expanded-tables/hcfa-girls-percentiles-expanded-tables.xlsx?sfvrsn=71b282d1_13",
    "hcfa-boys": "https://cdn.who.int/media/docs/default-source/child-growth/child-growth-standards/indicators/head-circumference-for-age/expanded-tables/hcfa-boys-percentiles-expanded-tables.xlsx?sfvrsn=c266c88f_7",
}


def sheet_rows(path):
    with ZipFile(path) as archive:
        strings = [''.join(t.itertext()) for t in ET.fromstring(archive.read('xl/sharedStrings.xml'))]
        sheet = ET.fromstring(archive.read('xl/worksheets/sheet1.xml'))
        for row in sheet.findall('.//{*}row'):
            data = []
            for cell in row.findall('{*}c'):
                value = cell.findtext('{*}v')
                data.append(strings[int(value)] if cell.get('t') == 's' else value)
            if any(data):
                yield data


def extract(path):
    rows = sheet_rows(path)
    header = next(rows)
    if header[0] not in ('Age', 'Day') or header[1:4] != ['L', 'M', 'S']:
        raise ValueError(f'Unexpected columns in {path}')
    expected = {header.index(f'P{p}'): NormalDist().inv_cdf(p / 100)
                for p in (1, 3, 5, 10, 15, 25, 50, 75, 85, 90, 95, 97, 99)}
    result = ['day,L,M,S']
    for day, row in enumerate(rows):
        if int(row[0]) != day or len(row) != len(header):
            raise ValueError(f'Unexpected row in {path} at day {day}')
        power, median, scale = map(float, row[1:4])
        text = f'{power:.4f},{median:.4f},{scale:.5f}'
        if list(map(float, text.split(','))) != [power, median, scale]:
            raise ValueError(f'Loss of precision in {path} at day {day}')
        for column, z in expected.items():
            multiplier = (1 + power * scale * z) ** (1 / power) if power else exp(scale * z)
            # The published percentile columns are rounded to the nearest 0.001.
            if abs(median * multiplier - float(row[column])) > 0.00050001:
                raise ValueError(f'{path} day {day} mismatch at {header[column]}')
        result.append(f'{day},{text}')
    if len(result) != 1858:
        raise ValueError(f'Incomplete age range in {path}')
    return '\n'.join(result) + '\n'


if __name__ == '__main__':
    CACHE.mkdir(parents=True, exist_ok=True)
    OUTPUT.mkdir(parents=True, exist_ok=True)
    for name, url in SOURCES.items():
        source = CACHE / f'{name}.xlsx'
        if not source.exists():
            with urlopen(url, timeout=30) as response:
                source.write_bytes(response.read())
        (OUTPUT / f'{name}.csv').write_text(extract(source), encoding='ascii', newline='\n')
        print(name, 'OK')
