# DragonReign 1.6.1 — egg effect shop

LukeSMP currently has DragonEggEffects 2.0, configured for Speed I and Resistance I.
DragonReign now provides its own player-controlled shop. The direct AxAuctions egg-sale protection
is included in this jar.

Carrying the egg does not block commands or menus. Version 1.6.1 removes the blanket
restrictions from 1.6.0; existing command-blocklist settings are ignored.

## Players

- `/dr effects` (also `/dr effect`) opens the effect shop while carrying the tracked egg.
- Click an effect, review its price and confirm to buy a permanent player unlock.
- Each effect costs **5,000 server coins by default**, with a separate configurable price.
- Pick one unlocked effect at a time; changing an unlocked choice costs nothing.
- `/dr effects off` turns it off. Unlocks remain yours after death, logout, restart,
  egg transfer or loss. Your chosen effect resumes when you carry the egg again.
- The choice grants no power while the egg is placed, held by somebody else, or hidden
  in a bundle. Another untracked dragon egg does not qualify.

Available effects: Speed, Resistance, Haste, Night Vision, Fire Resistance and Jump Boost.
All start at level I. Speed, Resistance, Haste and Jump Boost may be set to level II;
the others stay at I. There are no instant effects, invisibility or high-level resistance.

## Level II versus reward tier 2

Players do not purchase a separate level II upgrade. An admin uses `/dr gui` →
Egg Effect Shop and left-clicks the experience bottle under Speed, Resistance,
Haste or Jump Boost to set its level to II. All unlocked users receive that level.
Night Vision and Fire Resistance stay at I.

Hold-reward tiers are separate: the default interval is 60 minutes of active carrying
per payout, so the second reward follows the second completed interval. AFK time does
not count, qualifying kill bonuses may speed progress, and ownership loss resets the
ladder by default. `/dr rewards` explains the configured payouts.

## Admins

Open `/dr gui` → **Egg Effect Shop**:

- Top switch: enable or disable the whole system.
- Effect icon: make that effect available or unavailable.
- Gold ingot: left-click adds 100 coins, right-click subtracts 100; shift changes 1,000.
- Experience bottle: left/right changes the level within the safe limits.

For exact prices, edit `egg-effects.effects.<effect>.cost` in config.yml and `/dr reload`.
Zero means free. Prices use Vault money. Paid purchases are unavailable without a working
economy provider; free unlocks work without Vault. Price changes affect future purchases,
while level and availability changes also apply to previous unlocks.

Players have `dragonreign.command.effects` by default. Admin controls require
`dragonreign.command.gui`, also granted by `dragonreign.admin`. Admin/bypass permissions
do not skip payment or the requirement to carry the tracked egg.

## Install on LukeSMP

1. Stop the server and back up DragonReign and DragonEggEffects data.
2. Replace the old DragonReign jar with DragonReign-1.6.1.jar. Keep only one version.
3. Move **DragonEggEffects-2.0.jar** out of plugins. Keep its config backup.
4. Keep Vault and LukeSMP's economy provider installed. Start the server.
5. Set prices in the admin GUI and test one purchase with a non-op carrier.

DragonReign intentionally pauses its effect shop while DragonEggEffects is enabled;
otherwise the old plugin could keep granting extra effects for free. It does not remove
or edit the old plugin automatically. No existing free effects are converted into paid
unlocks. Old untagged eggs may need to be placed and picked up once to gain their tracked ID.

## Behavior and payment safety

- Eligibility is checked before purchase and once per second while an effect is active.
  Placing, transferring or losing the egg removes DragonReign's effect within one second.
- Only effects applied by this service are removed. Existing potions/beacons are not
  overwritten. When another source replaces an effect, DragonReign leaves it alone.
- The service stops its effects on disable/logout. Night Vision uses a longer refresh
  duration to prevent flicker. If the process crashes, potion expiry is the fallback
  (up to three seconds for most effects; fifteen seconds for Night Vision).
- Confirmation quotes expire after 30 seconds. Price/level/permission/ownership changes
  are checked again before payment. Duplicate confirmations cannot charge an owned unlock.
- Purchases and choices are saved atomically to `effect-unlocks.yml`, independently of
  the egg respawn ledger. Short synchronous writes occur only on purchases/choice changes.
- A durable pending payment is written before charging. An uncertain economy response,
  crash during payment, or failed final save blocks further purchases for that player.
  Staff get a log/inbox notice for runtime failures. If the final save fails, a refund is
  attempted once; its result still requires review. Nothing automatically retries a charge.

For an unresolved payment, stop the server, back up `effect-unlocks.yml`, and check the
economy transaction log for the UUID and amount in `players.<uuid>.pending`. If the payment
was retained, set `players.<uuid>.unlocks.<effect_key>: true`; if it was declined/refunded,
do not grant it. Remove only that player's pending section after reconciling, then restart.
Do not delete the whole unlock file: that would erase everyone's purchases.

## Verification

The full plugin compiles against Paper 26.1.2 with Java release 21. `test.ps1` covers 11
auction regression cases and 24 effect purchase cases. A separate disposable Paper server
loaded the plugin and passed 36 integration checks covering registry lookup, real item/GUI
creation, the Vault adapter, quote changes, carrier identity, effect removal, external
potions and admin controls. Integration participants/economy are test doubles; the tests
do not constitute an end-to-end purchase on LukeSMP or a visual client review.

The integration fixture is in `src/integration/java/EffectIntegrationSmoke.java`. It is
test-only and must never be installed on a real server: it shuts down its test server.
It requires Paper, DragonReign, Vault and Mockito 5.23.0. Neither the fixture nor test
dependencies are packaged in the release jar. No live LukeSMP files were changed.
