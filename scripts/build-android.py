"""Build the public-font Android TV APK with the official Android SDK tools."""
import argparse
import os
from pathlib import Path
import shutil
import subprocess
from tempfile import TemporaryDirectory
from zipfile import ZipFile

from font_assets import ROOT, write_widget_archive

ANDROID = ROOT / 'android'


def build(args, work):
    env = {**os.environ, 'JAVA_HOME': str(args.java_home)}
    sdk = args.build_tools

    def run(*command):
        subprocess.run(command, cwd=ROOT, env=env, check=True)

    assets = work / 'assets'
    web = assets / 'web'
    res = work / 'res/drawable-nodpi'
    classes = work / 'classes'
    for folder in (web, res, classes):
        folder.mkdir(parents=True)

    archive = work / 'web.zip'
    write_widget_archive(archive, include_private=False)
    with ZipFile(archive) as public_web:
        for name in public_web.namelist():
            if name != 'config.xml':
                public_web.extract(name, web)
    shutil.copyfile(ANDROID / 'device.js', web / 'device.js')
    for notice in ('LICENSE', 'THIRD_PARTY_NOTICES.md'):
        shutil.copyfile(ROOT / notice, web / notice)

    icon = ROOT / 'app/icon.png'
    shutil.copyfile(icon, res / 'cleanframe_icon.png')
    banner_icon = work / 'banner-icon.png'
    run('sips', '-z', '144', '144', icon, '--out', banner_icon)
    run('sips', '-p', '180', '320', '--padColor', '17191D', banner_icon,
        '--out', res / 'cleanframe_banner.png')

    run(sdk / 'aapt2', 'compile', '--dir', work / 'res', '-o', work / 'resources.zip')
    unsigned = work / 'unsigned.apk'
    run(sdk / 'aapt2', 'link', '-o', unsigned, '-I', args.platform_jar,
        '--manifest', ANDROID / 'AndroidManifest.xml', '-A', assets, work / 'resources.zip')
    run(args.java_home / 'bin/javac', '--release', '8', '-classpath', args.platform_jar,
        '-d', classes, *sorted((ANDROID / 'src').rglob('*.java')))
    run(sdk / 'd8', '--release', '--min-api', '26', '--lib', args.platform_jar,
        '--output', work, *sorted(classes.rglob('*.class')))
    with ZipFile(unsigned, 'a') as package:
        package.write(work / 'classes.dex', 'classes.dex')

    aligned = work / 'aligned.apk'
    signed = work / 'CleanFrame-Android-TV.apk'
    run(sdk / 'zipalign', '-f', '4', unsigned, aligned)
    run(sdk / 'apksigner', 'sign', '--ks', args.keystore, '--ks-pass',
        f'file:{args.password_file}', '--v4-signing-enabled', 'false', '--out', signed, aligned)
    run(sdk / 'apksigner', 'verify', '--verbose', signed)
    args.output.parent.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(signed, args.output)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    for name in ('java-home', 'build-tools', 'platform-jar', 'keystore', 'password-file'):
        parser.add_argument(f'--{name}', required=True, type=lambda value: Path(value).resolve())
    parser.add_argument('--output', type=Path, default=ROOT / 'dist/CleanFrame-Android-TV.apk')
    args = parser.parse_args()
    with TemporaryDirectory(prefix='cleanframe-android-') as tmp:
        build(args, Path(tmp))
    print(f'Built {args.output}')


if __name__ == '__main__':
    main()
