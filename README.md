<p align="center">
  <img src="docs/images/banner.jpg" alt="uxmBackup: backups from inside the server" width="100%">
</p>

<p align="center">
  <a href="https://github.com/UXPLIMA/uxm-backup/releases/latest"><img alt="Release" src="https://img.shields.io/badge/dynamic/json?url=https%3A%2F%2Fraw.githubusercontent.com%2FUXPLIMA%2Fuxm-backup%2Fmain%2F.release-please-manifest.json&query=%24%5B%27.%27%5D&label=release&prefix=v&color=4c9a2a"></a>
  <a href="https://github.com/UXPLIMA/uxm-backup/actions/workflows/ci.yml"><img alt="CI" src="https://github.com/UXPLIMA/uxm-backup/actions/workflows/ci.yml/badge.svg"></a>
  <img alt="Paper | Folia 26.2+" src="https://img.shields.io/badge/Paper%20%7C%20Folia-26.2%2B-62b47a">
  <img alt="GPL-3.0" src="https://img.shields.io/badge/license-GPL--3.0-blue">
</p>

**uxmBackup** takes backups from inside a Paper or Folia server. Worlds, folders and databases go into one zip
with a manifest of every file and its checksum, on a schedule, to as many storages as you name. Each storage keeps
its own retention rules, and a backup can be read back and checked at any time.

One jar, nothing else required. Every setting is a plain file, and a password can be read from the environment so
it never sits in one.

**[Download](https://github.com/UXPLIMA/uxm-backup/releases/latest)** ·
**[Manual](https://docs.uxplima.com/minecraft/plugins/uxmbackup)** ·
**[Report a bug](https://github.com/UXPLIMA/uxm-backup/issues)**

## What it does

### Sets on a schedule

<img src="docs/images/archives.jpg" alt="The backups window with an archive hovered, showing its set, size, time and state" width="100%">

A set names the worlds, folders and databases one backup takes, where it goes and when it runs: five cron fields or
a period such as `6h`. Out of the box the `full` set runs every night at 04:00 and the `light` set every six hours.
A world is saved to disk before it is read, and other plugins get a moment to write their state first.

### Anywhere you keep files

A local folder, SFTP, any S3 endpoint (MinIO, Backblaze B2, Wasabi, Hetzner), WebDAV or FTPS. Each storage removes
its oldest archives by count, size or age, and never its newest, so a server that was off for a month still has its
last copy.

### Checked and restorable

`/uxmbackup verify` reads an archive back against its manifest. A restore runs only from the console, in three
steps: see what it would replace, extract it beside the server, or put it back in place with a token and a
passphrase while nobody is online. A database dump is written beside the server and never applied to a running
database.

### Told when it ends

A Discord webhook and effect lines for a run that starts, finishes, finishes in part, fails or is refused for lack of
disk space.

## Install

Download `uxmBackup-<version>.jar` from the [latest release](https://github.com/UXPLIMA/uxm-backup/releases/latest),
check it against `SHA256SUMS`, put it in `plugins/` and start the server. Paper or Folia 26.2 or later, Java 25.
`/uxmbackup doctor` says whether everything is in order. More in [the manual](https://docs.uxplima.com/minecraft/plugins/uxmbackup).

## Build

```sh
./gradlew build       # format check, static analysis, the shaded jar and its check
./gradlew runServer   # a local Paper server with the plugin
```

More in [docs/README.md](docs/README.md). Every picture on this page was taken in game on a test server.

By [UXPLIMA](https://github.com/UXPLIMA) · GPL-3.0
