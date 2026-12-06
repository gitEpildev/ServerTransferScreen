"""Build and verify exact CraftBukkit/Spigot releases from the upstream source pins."""
import argparse
import json
import os
from pathlib import Path
import subprocess
from runtime import PINS, download, java

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument('game')
parser.add_argument('directory', type=Path)
args = parser.parse_args()
pin = PINS['buildtools'][args.game]
root = args.directory.resolve()
root.mkdir(parents=True, exist_ok=True)
buildtools = download(root / 'BuildTools.jar',
    'https://hub.spigotmc.org/jenkins/job/BuildTools/201/artifact/target/BuildTools.jar',
    '81ed06f5ce5fb705b558bf9b3cc2c5c53cdd9742406c5338c452faa13a1e1c24')
settings = root / 'maven-settings.xml'
settings.write_text('''<settings><mirrors><mirror><id>central-mirror</id><mirrorOf>central</mirrorOf>
<url>https://maven-central.storage-download.googleapis.com/maven2/</url></mirror></mirrors></settings>''')
env = dict(os.environ, MAVEN_ARGS='--settings ' + str(settings),
           JAVA_HOME=str(Path(java(pin['java'])).resolve().parent.parent))
with (root / 'build-output.log').open('w') as log:
    subprocess.run([java(pin['java']), '-Xmx2G', '-jar', str(buildtools), '--rev', pin['revision'],
                    '--compile', 'craftbukkit,spigot', '--nogui'], cwd=root, env=env,
                   stdout=log, stderr=subprocess.STDOUT, check=True)
revision = subprocess.check_output(['git', 'rev-parse', 'HEAD'], cwd=root / 'BuildData', text=True).strip()
actual = json.loads((root / 'BuildData/info.json').read_text())['minecraftVersion'].split('_')[0]
assert actual == args.game and revision == pin['build_data'], (actual, revision)
for platform in ['craftbukkit','spigot']:
    assert (root / f'{platform}-{args.game}.jar').is_file()
print('Verified upstream CraftBukkit and Spigot sources for ' + args.game)
