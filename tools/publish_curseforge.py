#!/usr/bin/env python3
"""Publishes the finished jars to CurseForge. Needs nothing but Python. Used by .github/workflows/publish.yml.

    publish_curseforge.py targets --minecraft all --loader all     what to give Gradle as -Ptargets
    publish_curseforge.py upload build/release --dry-run           says what it would send, and sends nothing
    publish_curseforge.py upload build/release --release-type beta

From the environment: CURSEFORGE_TOKEN (an API token), CURSEFORGE_PROJECT_ID (the number on the project's page),
and CHANGELOG_TEXT, if the entry in CHANGELOG.md is not the one to use.
"""
import argparse, json, os, re, sys, time, uuid, zipfile
import urllib.error, urllib.request
from pathlib import Path

API = os.environ.get('CURSEFORGE_API', 'https://minecraft.curseforge.com/api').rstrip('/')
ROOT = Path(__file__).resolve().parent.parent
MOD = 'Till Death'
JAR = re.compile(r'till-death-(?P<loader>fabric|neoforge|forge)-(?P<minecraft>\d+(?:\.\d+)+)-(?P<version>\d.*)\.jar')

LOADERS = {'fabric': 'Fabric', 'neoforge': 'NeoForge', 'forge': 'Forge'}
# Every line of the mod, oldest first: where it is built, and for which loaders. All of them are LTS.
LINES = {
    '1.20.1': ['forge', 'fabric'],  # NeoForge for 1.20.1 is still a Forge at heart and runs the same jar.
    '1.21.1': ['forge', 'neoforge', 'fabric'],
    '26.x': ['forge', 'neoforge', 'fabric'],
}


class Trouble(Exception):
    """Something the reader can do something about. Hopeless if it will be the same for every other file."""

    def __init__(self, text, hopeless=False):
        super().__init__(text)
        self.hopeless = hopeless


def line_of(minecraft):
    return minecraft if minecraft in LINES else minecraft.split('.')[0] + '.x'


def java_of(minecraft):
    return {'1.20.1': 'Java 17', '1.21.1': 'Java 21'}.get(minecraft, 'Java 25')


# ---- Which targets

def targets(minecraft, loader):
    if minecraft != 'all' and minecraft not in LINES:
        raise Trouble(f'There is no Minecraft line called {minecraft}. There are: all, {", ".join(LINES)}.')
    if loader != 'all' and loader not in LOADERS:
        raise Trouble(f'There is no loader called {loader}. There are: all, {", ".join(LOADERS)}.')
    chosen = []
    for line, loaders in LINES.items():
        if minecraft not in ('all', line):
            continue
        if loader == 'neoforge' and 'neoforge' not in loaders:
            note = f'NeoForge {line} runs the Forge jar, which is published for both. Choose forge to publish it.'
            if minecraft == line:
                raise Trouble(note)
            print(note, file=sys.stderr)
            continue
        chosen += [f'{line}-{name}' for name in loaders if loader in ('all', name)]
    return ','.join(chosen)


# ---- Talking to CurseForge

def ask(path, token, body=None, kind=None):
    """One request. Only repeated if CurseForge cannot have acted on it."""
    request = urllib.request.Request(f'{API}/{path}', data=body, headers={'X-Api-Token': token, 'User-Agent': 'till-death-publish', 'Accept': 'application/json'})
    if kind:
        request.add_header('Content-Type', kind)
    waits = [5, 20, 60]
    while True:
        try:
            with urllib.request.urlopen(request, timeout=300 if body else 60) as answer:
                return json.loads(answer.read())
        except urllib.error.HTTPError as error:
            said = error.read().decode('utf-8', 'replace')
            try:
                said = json.loads(said).get('errorMessage') or said
            except (ValueError, AttributeError):
                pass
            # 429 is a refusal, so asking again is safe. Any other failure of an upload may have come after the file arrived.
            if waits and (error.code == 429 or (body is None and error.code >= 500)):
                time.sleep(waits.pop(0))
                continue
            hint = {
                401: ' The token is not valid. Make a new one at https://www.curseforge.com/account/api-tokens',
                403: ' The token may not do this. It has to belong to someone who may upload to the project.',
                404: ' Is the project id right?' if body else '',
            }.get(error.code, ' Look at the project\'s files before trying again: it may have arrived.' if body and error.code >= 500 else '')
            raise Trouble(f'CurseForge answered {error.code}: {" ".join(said.split())[:300]}{hint}', error.code in (401, 403, 404)) from None
        except (urllib.error.URLError, TimeoutError, ConnectionError) as error:
            if waits and body is None:
                time.sleep(waits.pop(0))
                continue
            doubt = ' Look at the project\'s files before trying again: it may have arrived.' if body else ''
            raise Trouble(f'Could not reach CurseForge: {getattr(error, "reason", error)}.{doubt}') from None
        except ValueError:
            raise Trouble('CurseForge answered with something that is not JSON.') from None


class Shelf:
    """The numbers CurseForge has for versions, loaders and the like."""

    def __init__(self, token):
        kinds = {kind['id']: kind['name'] for kind in ask('game/version-types', token)}
        self.known = {}
        for version in ask('game/versions', token):
            kind = kinds.get(version['gameVersionTypeID'])
            if kind:
                self.known.setdefault((kind, version['name']), version['id'])

    def number(self, name, *kinds):
        # The same name can stand for a Bukkit or an add-on version, so the kind has to fit too.
        for kind in kinds:
            if (kind, name) in self.known:
                return self.known[kind, name]
        raise Trouble(f'CurseForge does not know "{name}" as {" or ".join(kinds)}. Mods cannot be uploaded for it yet.')


# ---- The files

def changelog(version):
    text = os.environ.get('CHANGELOG_TEXT', '').strip()
    if text:
        return text
    path = ROOT / 'CHANGELOG.md'
    entry = re.search(rf'^## \[?{re.escape(version)}\]?[^\n]*\n(.*?)(?=^## |\Z)', path.read_text(encoding='utf-8') if path.exists() else '', re.M | re.S)
    if not entry or not entry.group(1).strip():
        raise Trouble(f'CHANGELOG.md has no entry "## {version}". Write one, or give a text for the changelog.')
    return entry.group(1).strip()


def jars(folder):
    """Every jar to publish, oldest Minecraft first, so that the newest ends up on top."""
    found = []
    for path in sorted(Path(folder).glob('*.jar')):
        name = JAR.fullmatch(path.name)
        if not name:
            raise Trouble(f'{path.name} is not named like one of our jars: till-death-<loader>-<minecraft>-<version>.jar')
        if not zipfile.is_zipfile(path):
            raise Trouble(f'{path.name} is damaged: it is not a jar.')
        if line_of(name['minecraft']) not in LINES:
            raise Trouble(f'{path.name} is for Minecraft {name["minecraft"]}, which is not one of our lines: {", ".join(LINES)}')
        found.append((path, name['loader'], name['minecraft'], name['version']))
    if not found:
        raise Trouble(f'There are no jars in {folder}. Build them first: ./gradlew release')
    if len({version for *_, version in found}) > 1:
        raise Trouble('The jars are not all of the same version of the mod. Empty the folder and build again.')
    return sorted(found, key=lambda jar: ([int(n) for n in jar[2].split('.')], ['forge', 'neoforge', 'fabric'].index(jar[1])))


def about(loader, minecraft, version, release_type, text, shelf):
    """What CurseForge wants to know about a file."""
    loaders = [LOADERS[loader]]
    if loader == 'forge' and 'neoforge' not in LINES[line_of(minecraft)]:
        loaders.append(LOADERS['neoforge'])
    major = '.'.join(minecraft.split('.')[:2])
    tags = [(minecraft, f'Minecraft {major}', major)] + [(name, 'Modloader') for name in loaders]
    tags += [(java_of(minecraft), 'Java'), ('Client', 'Environment'), ('Server', 'Environment')]
    data = {
        'displayName': f'{MOD} {version} — {" & ".join(loaders)} {minecraft} (LTS)',
        'releaseType': release_type,
        'changelogType': 'markdown',
        'changelog': text,
        'gameVersions': [shelf.number(*tag) for tag in tags] if shelf else [],
    }
    if loader == 'fabric':
        data['relations'] = {'projects': [{'slug': 'fabric-api', 'type': 'requiredDependency'}]}
    return data, [tag[0] for tag in tags]


def parcel(data, path):
    """The metadata and the file, as a form."""
    edge = uuid.uuid4().hex
    head = (
        f'--{edge}\r\nContent-Disposition: form-data; name="metadata"\r\nContent-Type: application/json; charset=utf-8\r\n\r\n{json.dumps(data)}\r\n'
        f'--{edge}\r\nContent-Disposition: form-data; name="file"; filename="{path.name}"\r\nContent-Type: application/java-archive\r\n\r\n'
    )
    return head.encode() + path.read_bytes() + f'\r\n--{edge}--\r\n'.encode(), f'multipart/form-data; boundary={edge}'


def summary(rows, heading):
    """A table on the page of the workflow run."""
    if os.environ.get('GITHUB_STEP_SUMMARY'):
        with open(os.environ['GITHUB_STEP_SUMMARY'], 'a', encoding='utf-8') as page:
            page.write(f'### {heading}\n\n| File | For | |\n|---|---|---|\n' + ''.join(f'| {name} | {", ".join(tags)} | {result} |\n' for name, tags, result in rows) + '\n')


def upload(folder, release_type, dry_run):
    token, project = os.environ.get('CURSEFORGE_TOKEN', '').strip(), os.environ.get('CURSEFORGE_PROJECT_ID', '').strip()
    missing = []
    if not token:
        missing.append('CURSEFORGE_TOKEN is not set. Make a token at https://www.curseforge.com/account/api-tokens and save it as a repository secret.')
    if not project:
        missing.append('CURSEFORGE_PROJECT_ID is not set. It is the number under "About Project" on the project\'s page. Save it as a repository variable.')
    elif not project.isdigit():
        raise Trouble(f'CURSEFORGE_PROJECT_ID has to be a number, not "{project}".')
    if missing and not dry_run:
        raise Trouble('\n'.join(missing))
    for line in missing:
        print(f'Note: {line}')

    files = jars(folder)
    text = changelog(files[0][3])
    shelf = Shelf(token) if token else None
    # Everything is looked up before anything is sent, so that a version CurseForge does not know stops all of it.
    ready = [(path, *about(loader, minecraft, version, release_type, text, shelf)) for path, loader, minecraft, version in files]

    rows, failed = [], False
    for path, data, tags in ready:
        if dry_run:
            print(f'\n{path.name}  ({path.stat().st_size:,} bytes)\n  {data["displayName"]}\n  for: {", ".join(tags)}')
            print('  would send: ' + json.dumps({**data, 'changelog': f'({len(text)} characters)'}, ensure_ascii=False))
            rows.append((path.name, tags, 'would be uploaded'))
            continue
        try:
            answer = ask(f'projects/{project}/upload-file', token, *parcel(data, path))
            print(f'{path.name}: uploaded as file {answer["id"]}')
            rows.append((path.name, tags, f'uploaded as file {answer["id"]}'))
        except Trouble as trouble:
            failed = True
            if trouble.hopeless:
                raise
            print(f'{path.name}: NOT uploaded. {trouble}', file=sys.stderr)
            rows.append((path.name, tags, 'not uploaded'))
    if dry_run:
        print(f'\nDry run: nothing was uploaded. Changelog for all of them:\n\n{text}')
    summary(rows, 'Dry run: nothing was uploaded' if dry_run else 'Uploaded to CurseForge')
    if failed:
        raise Trouble('Not everything was uploaded. Run it again for only what is missing.')


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    jobs = parser.add_subparsers(dest='job', required=True)
    which = jobs.add_parser('targets')
    which.add_argument('--minecraft', default='all')
    which.add_argument('--loader', default='all')
    send = jobs.add_parser('upload')
    send.add_argument('folder')
    send.add_argument('--release-type', choices=('release', 'beta', 'alpha'), default='release')
    send.add_argument('--dry-run', action='store_true')
    given = parser.parse_args()
    try:
        if given.job == 'targets':
            print(targets(given.minecraft, given.loader))
        else:
            upload(given.folder, given.release_type, given.dry_run)
    except Trouble as trouble:
        sys.exit(f'{trouble}')


if __name__ == '__main__':
    main()
