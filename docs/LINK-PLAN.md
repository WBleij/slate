# Link plan (phones talking to each other)

Status: Phase 1 works on real phones (tested by the owner). Phase 2 is next.

## Decisions
- Transport: Bluetooth Low Energy broadcast ("adverts"), no pairing, no internet. Messages repeated about 10 times, receivers de-duplicate.
- The message format must not depend on the transport, so Wi-Fi hotspot or LoRa can be added later without rewriting.
- Never "mark now". Always "mark at timecode T" with about 1 s of lead, so message delay does not matter.
- Option A (standard): every phone has its own TC device from the same jam group and uses its own timecode.
- Option B (back-up): one phone R has a TC device and beacons its timecode every second. Slaves keep a virtual clock (offset + drift, keep the lowest-delay beacons, NTP style). Marks show the error, for example "+-12 ms". Not frame-exact, so it is flagged as derived.
- Group: 4-digit code typed on the second phone. Only phones with the same code listen to each other.
- Master/slave: master marks and every slave follows. "Any phone can mark" lets camera operators mark on their own phone too.

## Messages (small, repeated)
1. Hello: group code, A or B, name. Every few seconds.
2. Time: R's timecode now. Every second. B only.
3. Mark: number, timecode T, scene, shot, take.
4. Heard: slave confirms mark number. Master shows "11 of 12".

## Phases
1. **Phase 1 (A), DONE, works on real phones:** Java send + listen with precise receive timestamps; BLE_ADVERTISE permission; group code pairing; mark at timecode T; "heard by"; Link list with signal and heard/missed.
2. **Phase 2 (B):** timecode beacons, virtual clock, error shown on home and in marks, hold-over with "derived, X s ago", amber after 1-2 min.
3. **Phase 3:** LE Coded PHY long range where both phones support it (show "Long range on/Standard range"); only if tests need it, a second transport (hotspot Wi-Fi or LoRa).

## Reuse
Existing: `peers`, `setPeer`, rtt/latency, `groupLead`, Link menu, BLE scan code in MainActivity, "turn Bluetooth on" prompt, `est`/units model (add a "phone" unit kind for option B).

## Testing
- Simulated 2-3 phone test with random delay and lost messages (logic only).
- Real test needs at least 2 phones (3 for the group; one with and one without TC device for B).

## Open risks
- Samsung A52s: BLE advertising and Coded PHY support unknown until tested.
- Many phones at once on a busy set: lost messages, slower B settling.
- Beyond about 100 m needs another transport.

## Phase 1 status
Built: Java link scan + advertise (manufacturer id 0xFFFF, a test id; get a real one before release), BLUETOOTH_ADVERTISE, JS messages (hello, mark with frame number, heard), group code filter, dedupe, mark at frame T, "heard X of Y", signal in the Link list. Browser keeps the simulation; the app (SlateNative.linkStart) uses real phones. Two-page simulated test with 30% loss passes.
Skipped: scene/shot/take in the mark message (receiver uses its own slate), phone-clock marks (need same TC), encryption, Hello name editing, advertiser limits (some phones allow one advert at a time, so mark replaces hello for ~1.3 s).
Unchecked: Java never compiled here, real range, real delay (lead is assumed 250 ms), phones that cannot advertise.


## Phase 1b (built)
Lead 500 ms for real links (setPeer no longer resets it to 195 ms). Per-phone OK/LATE ms in the marks list. Master opens a link (random code, kept), slaves join once (auto-reconnect). Any-phone-can-mark is master-only, slave MARK greyed + toast. Hello flags: 1 master, 2 calibrated, 4 any can mark. Not done: the code is visible in adverts (not a secret); calibration shows yes/no, not 'X ms late'; X-removal block resets on restart.

## Wi-Fi route (built, Android only)
Why: iOS apps cannot advertise custom Bluetooth data and have no Coded PHY, so Bluetooth alone is not cross-platform. Same messages now also go as UDP broadcast on port 47474 (sent 3 times, to every interface's broadcast address, so a phone hotspot works too). Both routes run at once; the existing dedupe (sender/counter) keeps the first copy. Link list shows "Wi-Fi and Bluetooth ...". Next: Phase 2 over both routes (round-trip time requests over Wi-Fi). Skipped: manual IP entry, iOS app, Wi-Fi status row in the Link page. Risks: client isolation on shared Wi-Fi, a hotspot phone cannot also join another Wi-Fi, Android 17 (target 37) needs ACCESS_LOCAL_NETWORK. Java UDP core was compiled and run on a PC, the Android part was not.

## Phase 2 (built, option B)
A phone with a lock sends a timecode beacon (message type 4: frame u32, fraction u16, rate u16) on every other 1.1 s tick (Hello takes the other ticks, adverts last 0.9 s so one advert slot is enough). A phone without a lock keeps the samples of the last 30 s, takes the offset with the least delay (the max, like the TC units do), error = half the spread + 3 ms (Wi-Fi) or 10 ms (Bluetooth), +20 ms with fewer than 3 samples, +0.05 ms per second without a beacon (50 ppm drift). Shows "DERIVED" (amber, never green), red after 90 s without a beacon, gives up after 300 s. Marks carry der:true and show "derived ±X ms". The follower uses the first sender it hears and ignores other beacons for 10 s; a different frame rate gives a toast and no derived clock. Simulated test: follower within 33 ms of the leader with 30% loss and random delays of up to 250 ms (reported error 66 ms). Assumed best-case delays (Wi-Fi 4 ms, Bluetooth 20 ms) must be measured on real phones. Skipped: round-trip requests over Wi-Fi (the more exact option), several sources, CSV column for derived, a clock-drift fit.

## Relay and slate check (built)
- Message type byte: low 4 bits type, high 4 bits TTL. Marks (2), answers (3) and slate messages (5) go out with TTL 1; a phone that hears one the first time passes it on once (random 30-130 ms for marks, 100-400 ms for answers; waits while its own mark or answer is on the air). So a phone in the middle bridges two phones out of range. Hello and the time beacon are not relayed. The master learns about a far phone from its relayed answer to the first mark; later marks list it.
- A mark or answer from a phone we never heard a Hello from creates a placeholder peer ("Phone XX"); a slave only treats its own master (linkMaster) as master.
- Slate message (type 5: scene 4 chars, shot 4 chars, take u16): the master sends it when its slate changes and every ~6.6 s. A slave compares at every incoming mark; if it differs a toast and a "slate differs" tag in the mark row appear, and the Link page offers "Use" to copy the master's slate. No silent overwrite.
- Slave toast when the master is out of range / back.
- Tests: tests/relay.js (chain A-B-C), tests/multi.js (6 phones). Simulated only: no collisions and no one-advert-at-a-time limit, so real Bluetooth can be worse. Each hop adds about 100-300 ms of the 500 ms lead, so a second hop usually shows LATE.

## Frame diff report (built)
- The slave's answer (type 3) now goes out after its own flash and carries: diff in 0.1 ms (signed, slave screen vs the master's mark frame), clock error (0.5 ms steps), fire delay (ms), frame diff (signed). Body 10 bytes, 17 in total.
- Master mark row: chip "OK +12.3 ms, +1 fr" (amber when the frame differs). CSV column linked_phones: "diff +12.3ms +1fr clock_err 1.5ms fire_delay 3ms" per phone.
- The master waits 3.5 s (was 2.5 s) before calling an unanswered mark LOST, because the answer now comes after the flash.
