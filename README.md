<h1 align="center">Java WebPoller</h1>

<p align="center">
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-MIT-blue.svg" alt="License: MIT"></a>
  <img src="https://img.shields.io/badge/Java-17%2B-ED8B00.svg" alt="Java 17+">
  <img src="https://img.shields.io/badge/Swing-desktop%20app-5382A1.svg" alt="Swing desktop app">
  <a href="https://github.com/simmeringc/java-webpoller/actions/workflows/build.yml"><img src="https://img.shields.io/github/actions/workflow/status/simmeringc/java-webpoller/build.yml?label=build" alt="Build"></a>
</p>

A Java Swing desktop app that watches web pages for changes, shows a word-level diff of what
changed, and sends an email when a change crosses a threshold you set.

![Java WebPoller tracking four websites](docs/images/main-window.png)

## Features

- **Multiple trackers:** Track several sites at once, each in its own tile with its own change threshold and polling interval.
- **Live difference:** Each tile shows the current difference from the baseline as a percentage.
- **Diff window:** Click the Diff percentage to see the words added and removed.
- **Email alerts:** Get an email when a change reaches your threshold, switch alerts on or off for each tracker, and set up SMTP through a config file or environment variables.
- **Page text only:** Markup, scripts and styles are ignored, so changes to tags, attributes and tracking scripts do not count.
- **Activity log:** A time-stamped log records tracker starts, detected changes, sent alerts and failed fetches, which are retried on the next poll.
- **Terminate:** Stop any tracker and remove its tile with its **Terminate** button.
- **Sample sites:** Pick a busy tech site from **Debug > Sample sites** to fill the form and try the app right away, with email alerts off.

## How change detection works

Each poll compares the visible text of the page with the baseline by counting the adjacent letter
pairs that both texts share. This is a variation of the
[Sørensen-Dice coefficient](https://en.wikipedia.org/wiki/S%C3%B8rensen%E2%80%93Dice_coefficient).
"FRANCE" gives the pairs FR, RA, AN, NC, CE, and a pair that appears several times counts several
times:

<img src="docs/images/similarity-formula.png" width="330" alt="similarity(s1, s2) = 2 x |pairs(s1) intersect pairs(s2)| / (|pairs(s1)| + |pairs(s2)|)">

For example, FRANCE and FRENCH share the pairs FR and NC:

<img src="docs/images/similarity-example.png" width="600" alt="Worked example: similarity(FRANCE, FRENCH) = 2 x 2 / (5 + 5) = 0.4">

A one-character word counts as a single pair, so a changed digit still registers. The app shows
the difference as a percentage, 100% minus the similarity. When the difference reaches your
threshold, the tracker records the change, sends an alert and makes the new page its baseline, so
the next change can alert again. Markup, scripts and styles are ignored, so changes to tags,
attributes and tracking scripts do not count.

## Build and run

You need Java 17 or newer and Maven 3.9 or newer.

```sh
git clone https://github.com/simmeringc/java-webpoller.git
cd java-webpoller
mvn clean install
java -jar target/java-webpoller.jar
```

Enter a URL, an optional email address, the change threshold in percent and the poll interval in
seconds, then press Enter. **Debug > Sample sites** fills the form with a busy tech site, a 30 second
interval and an example address, with email alerts off.

Click **Terminate** on a tile to stop that tracker.

## Email alerts

Alerts are off until SMTP settings exist. Put them as `key=value` lines in
`~/.config/java-webpoller/smtp.properties` (start from
[`config/smtp.properties.example`](config/smtp.properties.example)) or set
`WEBPOLLER_SMTP_HOST`, `WEBPOLLER_SMTP_PORT`, `WEBPOLLER_SMTP_SECURITY` (`starttls`, `ssl` or
`none`), `WEBPOLLER_SMTP_USERNAME`, `WEBPOLLER_SMTP_PASSWORD` and `WEBPOLLER_SMTP_FROM`. The host
and either a sender or a username are required, and a blank variable counts as unset. Values in
the file are taken literally, so a password can contain backslashes. Connections use STARTTLS or
TLS, always with TLS 1.2 or newer, except `none`, which is for local test servers only.

To keep the file elsewhere, set `WEBPOLLER_CONFIG` to its path, which must exist. A setting that
is present but wrong, such as a bad port, is reported in the log and leaves alerts off.

For Gmail, use `smtp.gmail.com` on port 587 and an
[app password](https://support.google.com/accounts/answer/185833) instead of your normal password.

## Notes

- Only plain HTML is read. Pages built by JavaScript or behind a login are not seen.
- Trackers are not saved between runs.
- Fetches time out after 15 seconds and read at most 5 MB of a page.
- Built with [jsoup](https://jsoup.org/), [diff-match-patch](https://central.sonatype.com/artifact/org.bitbucket.cowwoc/diff-match-patch/1.2)
  and [Angus Mail](https://eclipse-ee4j.github.io/angus-mail/).
- Tests run offline, and CI builds on Java 17 and 21.

## More screenshots

<details>
<summary>The Diff window</summary>

<br>

<img src="docs/images/diff-window.png" width="600" alt="The Diff window showing changed prices struck through in red and replaced in green">

</details>

## License

[MIT](LICENSE) © Conner Simmering
