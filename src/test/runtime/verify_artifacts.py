"""Fail packaging if platform APIs leak, metadata drifts or commands become public."""
from pathlib import Path
import json
import struct
import zipfile
import xml.etree.ElementTree as ET

root = Path(__file__).resolve().parents[3]
version = ET.parse(root / 'pom.xml').getroot().find('{*}version').text
for prefix, other in [('B', 'velocity'), ('V', 'bukkit')]:
    with zipfile.ZipFile(root / f'target/{prefix}-ServerTransferScreen-{version}.jar') as jar:
        names = jar.namelist()
        assert not any(n.startswith(('org/bukkit/', 'com/velocitypowered/api/')) for n in names)
        assert not any(n.startswith(f'gitepildev/uk/epildevconnect/transferscreen/{other}/') for n in names)
        for name in names:
            if name.startswith('gitepildev/uk/epildevconnect/transferscreen/') and name.endswith('.class'):
                assert struct.unpack('>H', jar.read(name)[6:8])[0] <= 65, name
        for name in ['config.yml','messages.yml','servers.yml']:
            assert 'defaults/' + name in names
        for language in ['en', 'nl', 'de', 'es', 'zh', 'pl']:
            assert 'languages/' + language + '.yml' in names
        if prefix == 'B':
            descriptor = jar.read('plugin.yml').decode()
            assert 'name: ServerTransferScreen' in descriptor
            assert '  bservertransferscreen:' in descriptor
            assert 'aliases: [btransferscreen, btscreen, bstscreen]' in descriptor
            assert "version: '" + version + "'" in descriptor
            assert 'permission: transferscreen.admin' in descriptor
            assert 'default: op' in descriptor
            assert 'author: GitEpildev' in descriptor
        else:
            descriptor = json.loads(jar.read('velocity-plugin.json'))
            assert descriptor['id'] == 'servertransferscreen'
            assert descriptor['name'] == 'ServerTransferScreen'
            assert descriptor['version'] == version
            assert descriptor['authors'] == ['GitEpildev']
    print(prefix + '-ServerTransferScreen packaging verified')
