# Tests

Browser tests with a simulated native app (two phones, 30% lost messages). They open `../index.html` in Chrome.

```
npm i puppeteer-core            # once, in this folder; Chrome must be at /usr/bin/google-chrome (change it in the scripts)
node link.js      # master/slave, name, hold to close
node derived.js                 # a phone without a lock follows the timecode of another phone
node volume.js                  # beep slider = phone volume
```
Each prints `ok ...` or `FAIL ...` and sets the exit code. They do not test real Bluetooth, Wi-Fi or the Java code.
