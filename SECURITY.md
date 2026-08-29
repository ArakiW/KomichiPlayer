# Security policy

## Reporting a vulnerability

Please open a GitHub issue without including credentials, cookies, private
media, or other sensitive user data. For a report that cannot safely be public,
use GitHub's private vulnerability reporting feature when it is available.

## Sensitive local data

The application can store Bilibili SESSDATA in Android private app storage.
Never paste a real cookie into an issue, commit, screenshot, log, or test
fixture. The public repository contains no valid login cookie or API key.

Release signing keys must be configured outside this repository. Public builds
use Android's standard debug signing behavior and release builds are unsigned
until the maintainer supplies a private signing configuration.
