"""Run isolated, checksum-pinned server and network acceptance. Never uses production files."""
import argparse
from contextlib import ExitStack
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import socket
import subprocess
import time
import urllib.request
import zipfile

HERE = Path(__file__).resolve().parent
REPO = HERE.parents[2]
PINS = json.loads((HERE / 'compatibility.json').read_text())
AGENT = 'ServerTransferScreen/1.0.0 (https://github.com/gitEpildev/ServerTransferScreen)'
VERSION = '1.0.0'


def download(target, url, sha):
    target.parent.mkdir(parents=True, exist_ok=True)
    if target.exists() and hashlib.sha256(target.read_bytes()).hexdigest() == sha:
        return target
    request = urllib.request.Request(url, headers={'User-Agent': AGENT})
    with urllib.request.urlopen(request, timeout=120) as source:
        data = source.read()
    if hashlib.sha256(data).hexdigest() != sha:
        raise AssertionError('Checksum mismatch: ' + target.name)
    target.write_bytes(data)
    return target


def distribution(cache, platform, game):
    pin = PINS[platform][game]
    return download(cache / pin['file'], f"https://fill-data.papermc.io/v1/objects/{pin['sha256']}/{pin['file']}", pin['sha256'])


def java(version):
    for key in (f'JAVA_HOME_{version}_X64', f'JAVA_{version}_HOME', 'JAVA_HOME'):
        if os.environ.get(key):
            executable = Path(os.environ[key]) / 'bin/java'
            result = subprocess.run([str(executable), '-version'], capture_output=True, text=True)
            if re.search(r'version "' + str(version) + r'[.\"]', result.stderr):
                return str(executable)
    executable = Path(f'/usr/lib/jvm/java-{version}-openjdk-amd64/bin/java')
    return str(executable) if executable.exists() else 'java'


def port():
    with socket.socket() as sock:
        sock.bind(('127.0.0.1', 0))
        return sock.getsockname()[1]


class Process:
    def __init__(self, stack, directory, command, stop):
        self.log = directory / 'acceptance.log'
        output = stack.enter_context(self.log.open('w'))
        self.proc = subprocess.Popen(command, cwd=directory, stdin=subprocess.PIPE, stdout=output,
                                     stderr=subprocess.STDOUT, text=True)
        self.stop = stop
        stack.callback(self.close)

    def mark(self):
        return len(self.log.read_text(errors='replace'))

    def send(self, command):
        self.proc.stdin.write(command + '\n')
        self.proc.stdin.flush()

    def wait(self, pattern, start=0, timeout=150):
        deadline = time.monotonic() + timeout
        while time.monotonic() < deadline:
            value = re.sub(r'\x1b\[[0-9;]*m', '', self.log.read_text(errors='replace')[start:])
            if re.search(pattern, value):
                return value
            if self.proc.poll() is not None:
                break
            time.sleep(.15)
        raise AssertionError(f'{self.log}: missing {pattern!r}\n{value[-2500:]}')

    def command(self, command, expect):
        start = self.mark()
        self.send(command)
        return self.wait(expect, start)

    def close(self):
        if self.proc.poll() is None:
            try:
                self.send(self.stop)
                self.proc.wait(timeout=45)
            except (subprocess.TimeoutExpired, BrokenPipeError):
                self.proc.terminate()
                try:
                    self.proc.wait(timeout=10)
                except subprocess.TimeoutExpired:
                    self.proc.kill()
                    self.proc.wait()


def config(directory, platform, mode='proxy'):
    directory.mkdir(parents=True)
    with zipfile.ZipFile(REPO / f'target/{platform}-ServerTransferScreen-{VERSION}.jar') as jar:
        for file in ['config.yml', 'messages.yml', 'servers.yml']:
            data = jar.read('defaults/' + file).decode()
            if file == 'config.yml':
                data = data.replace('bukkit-mode: proxy', 'bukkit-mode: ' + mode)
            if file == 'servers.yml':
                data = data.replace("  lobby: 'Lobby'", "  lobby-eu: 'Lobby EU'\n  eu: 'Survival EU'\n  build_world: 'Building World'")
                data = data.replace('    phases: {}', "    phases:\n      arrived:\n        subtitle: '<grey>You are now in <aqua><to_server></aqua>.</grey>'")
            (directory / file).write_text(data)


def backend(directory, server, number, mode='proxy'):
    directory.mkdir(parents=True)
    (directory / 'eula.txt').write_text('eula=true\n')
    (directory / 'server.properties').write_text(
        f'server-ip=127.0.0.1\nserver-port={number}\nonline-mode=false\nenforce-secure-profile=false\n'
        'pause-when-empty-seconds=-1\nlevel-type=minecraft:flat\ngenerate-structures=false\n'
        'view-distance=2\nsimulation-distance=2\nspawn-protection=0\nmax-tick-time=180000\n'
        'generator-settings={"biome":"minecraft:plains","layers":[{"height":1,"block":"minecraft:bedrock"},{"height":3,"block":"minecraft:stone"}]}\n')
    (directory / 'bukkit.yml').write_text('settings:\n  allow-end: false\n')
    config(directory / 'plugins/ServerTransferScreen', 'B', mode)
    shutil.copy2(REPO / f'target/B-ServerTransferScreen-{VERSION}.jar', directory / 'plugins')
    shutil.copy2(server, directory / 'server.jar')


def proxy(directory, server, number, backends):
    directory.mkdir(parents=True)
    (directory / 'forwarding.secret').write_text('isolated-local-test-only\n')
    routes = '\n'.join(f'"{name}" = "127.0.0.1:{value}"' for name, value in backends.items())
    (directory / 'velocity.toml').write_text(
        f'config-version="2.8"\nbind="127.0.0.1:{number}"\nonline-mode=false\nforce-key-authentication=false\n'
        'player-info-forwarding-mode="none"\n[servers]\n' + routes + '\ntry=["eu"]\n'
        '[forced-hosts]\n"lobby.example.com"=["eu"]\n"factions.example.com"=["eu"]\n"minigames.example.com"=["eu"]\n'
        '[advanced]\nconnection-timeout=2000\n')
    config(directory / 'plugins/servertransferscreen', 'V')
    shutil.copy2(REPO / f'target/V-ServerTransferScreen-{VERSION}.jar', directory / 'plugins')
    shutil.copy2(server, directory / 'velocity.jar')


def start(stack, directory, major, is_proxy=False):
    proc = Process(stack, directory, [java(major), '-DIReallyKnowWhatIAmDoingISwear=true', '-Xms128M',
                   '-Xmx1G', '-XX:ActiveProcessorCount=2', '-jar', 'velocity.jar' if is_proxy else 'server.jar'],
                   'shutdown' if is_proxy else 'stop')
    proc.wait(r'Done \(')
    proc.wait('ServerTransferScreen 1.0.0 ' + ('initialised' if is_proxy else 'enabled'), timeout=5)
    abbreviation = 'VSTS' if is_proxy else 'BSTS'
    proc.wait(r'\[' + abbreviation + r'\] Startup complete!', timeout=5)
    command = 'servertransferscreen reload' if is_proxy else 'bservertransferscreen reload'
    proc.command(command, 'ServerTransferScreen configuration reloaded')
    legacy = 'transferscreen reload' if is_proxy else 'btransferscreen reload'
    proc.command(legacy, 'ServerTransferScreen configuration reloaded')
    return proc


def client(stack, root, number, name='TransferTest', schema='1.21.11'):
    root.mkdir()
    proc = Process(stack, root, ['node', str(HERE / 'client.cjs'), str(number), name, schema], ':quit')
    proc.wait('READY')
    time.sleep(2)
    return proc


def assert_subtitles(proc, start, expected):
    time.sleep(.9)
    actual = re.findall(r'^SUBTITLE (.*)$', proc.log.read_text()[start:], re.M)
    if actual != expected:
        raise AssertionError(f'Subtitles mismatch: {actual!r}, expected {expected!r}')


def smoke(args):
    platform = args.platform
    server = args.server or distribution(args.cache, platform, args.game)
    number = port()
    major = 25 if args.game.startswith('26.') or args.game.startswith('4.') else 21
    is_proxy = platform == 'velocity'
    if is_proxy:
        proxy(args.directory, server, number, {'eu': port()})
    else:
        backend(args.directory, server, number, 'standalone')
    with ExitStack() as stack:
        proc = start(stack, args.directory, major, is_proxy)
        if args.client:
            bot = client(stack, args.directory / 'client', number, schema=args.client)
            proc.command('op TransferTest', 'operator|opped')
            bot.command('/bservertransferscreen preview arrived world build_world', 'SUBTITLE Welcome to Building World')
            start_at = bot.mark()
            bot.command('/bservertransferscreen reload', 'CHAT ServerTransferScreen configuration reloaded')
            assert_subtitles(bot, start_at, [])
    if proc.proc.returncode != 0:
        raise AssertionError('Unclean shutdown')
    print(f'PASS {platform} {args.game}: enable, reload, shutdown' + (', native player presentation' if args.client else ''), flush=True)


def network(args):
    paper = distribution(args.cache, 'paper', '1.21.11')
    velocity = distribution(args.cache, 'velocity', '4.3.1')
    numbers = {name: port() for name in ['eu', 'lobby-eu', 'unavailable', 'proxy-usa', 'proxy-eu']}
    for name in ['eu', 'lobby-eu']:
        backend(args.directory / name, paper, numbers[name])
    multiverse = download(args.cache / 'multiverse-core-5.8.2.jar',
        'https://cdn.modrinth.com/data/3wmN97b8/versions/de7TbcZG/multiverse-core-5.8.2.jar',
        '792252b6bbcf17c94ab8385e595281c830d7a40c946aea1832d8a010702bb630')
    shutil.copy2(multiverse, args.directory / 'eu/plugins')
    for name in ['proxy-usa', 'proxy-eu']:
        proxy(args.directory / name, velocity, numbers[name], {k: numbers[k] for k in ['eu', 'lobby-eu', 'unavailable']})
    # Exercise legacy folders through the real entrypoints.
    (args.directory / 'eu/plugins/ServerTransferScreen').rename(args.directory / 'eu/plugins/TransferScreen')
    (args.directory / 'proxy-usa/plugins/servertransferscreen').rename(args.directory / 'proxy-usa/plugins/transfer-screen')
    with ExitStack() as stack:
        servers = {name: start(stack, args.directory / name, 25) for name in ['eu', 'lobby-eu']}
        proxies = {name: start(stack, args.directory / name, 25, True) for name in ['proxy-usa', 'proxy-eu']}
        a = client(stack, args.directory / 'client-a', numbers['proxy-usa'], 'TransferA')
        b = client(stack, args.directory / 'client-b', numbers['proxy-eu'], 'TransferB')
        for bot in [a, b]:
            start_at = bot.mark()
            bot.command('/server lobby-eu', 'SUBTITLE You are now in Lobby EU.')
            assert_subtitles(bot, start_at, ['Sending you to Lobby EU...', 'You are now in Lobby EU.'])
            start_at = bot.mark()
            bot.command('/server eu', 'SUBTITLE Welcome to Survival EU')
            assert_subtitles(bot, start_at, ['Sending you to Survival EU...', 'Welcome to Survival EU'])
        start_at = a.mark()
        a.command('/server unavailable', 'SUBTITLE Could not reach unavailable.')
        assert_subtitles(a, start_at, ['Sending you to unavailable...', 'Could not reach unavailable.'])
        # Ordinary players cannot use management commands.
        start_at = a.mark()
        a.send('/bservertransferscreen preview arrived world build_world')
        time.sleep(1)
        assert_subtitles(a, start_at, [])
        servers['eu'].command('op TransferA', 'operator|opped')
        a.command('/bservertransferscreen preview arrived world build_world', 'SUBTITLE Welcome to Building World')
        servers['eu'].command('mv create build_world normal --world-type flat', r'(?i)complete|created|success')
        time.sleep(2)
        start_at = a.mark()
        a.command('/mvtp build_world', 'SUBTITLE Welcome to Building World')
        assert_subtitles(a, start_at, ['Sending you to Building World...', 'Welcome to Building World'])
        # Reconnecting through another proxy must create a fresh session.
        a.close()
        time.sleep(1)
        c = client(stack, args.directory / 'client-c', numbers['proxy-eu'], 'TransferA')
        assert_subtitles(c, 0, [])
        # Check proxy translation and local backend language separately.
        settings = args.directory / 'proxy-eu/plugins/servertransferscreen/config.yml'
        settings.write_text(settings.read_text().replace('language: custom', 'language: de'))
        proxies['proxy-eu'].command('servertransferscreen reload', 'wurde neu geladen')
        c.command('/server lobby-eu', 'SUBTITLE You are now in Lobby EU.')
        start_at = c.mark()
        c.command('/server eu', 'SUBTITLE Willkommen auf Survival EU')
        assert_subtitles(c, start_at, ['Du wirst zu Survival EU geschickt...', 'Willkommen auf Survival EU'])
        settings = args.directory / 'eu/plugins/TransferScreen/config.yml'
        settings.write_text(settings.read_text().replace('language: custom', 'language: pl'))
        servers['eu'].command('bservertransferscreen reload', 'ponownie wczytana')
        c.command('/bservertransferscreen preview arrived world build_world', 'SUBTITLE Witaj na Building World')
    print('PASS multi-proxy: both entry points, shared backends, one arrival, failure, admin restriction, Multiverse, cross-proxy reconnect and language reloads', flush=True)


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('mode', choices=['smoke', 'network'])
    parser.add_argument('--platform', default='paper', choices=['paper','velocity','bukkit','spigot'])
    parser.add_argument('--game', default='1.21.11')
    parser.add_argument('--server', type=Path)
    parser.add_argument('--client')
    parser.add_argument('--cache', type=Path, default=REPO / 'target/runtime-downloads')
    parser.add_argument('--directory', type=Path, required=True)
    args = parser.parse_args()
    args.cache = args.cache.resolve()
    args.directory = args.directory.resolve()
    if args.directory.exists():
        raise SystemExit('Refusing to replace an existing fixture: ' + str(args.directory))
    {'smoke': smoke, 'network': network}[args.mode](args)
