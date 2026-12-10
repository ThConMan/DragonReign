# Auction protection (1.6.1)

DragonReign rejects dragon eggs and egg-containing bundles at AxAuctions' pre-sale
boundary. It does not block commands, opening menus, using menus, or selling other items
because the player carries an egg. Vanilla protections still reject moving the egg itself
into containers. Players can keep carrying the egg during normal gameplay and rewards.

The blanket ExternalStorageProtectionListener from 1.5.1/1.6.0 was removed. Its
external-storage.blocked-commands configuration is ignored, even in existing config files.

The hook uses AxAuctionsPreSellEvent.getItem(), so it inspects the actual sale item even
if the seller's hand has changed. This protection also applies to admin/bypass sales.
The event signature was verified against LukeSMP's AxAuctions 2.7.8 jar. Hook behavior
is regression-tested with a fixture; no auction was created on the live server.

If the hook cannot load, the startup log reports the failure. Add DRAGON_EGG to the
auction plugin's native blacklist as a second safeguard. Other virtual storage plugins
must enforce their own item blacklist/API checks; DragonReign does not restrict their
entire command or GUI surface. It cannot inspect arbitrary plugin databases.

## Install

Stop the server, replace the previous DragonReign jar with DragonReign-1.6.1.jar,
and restart. Keep only one DragonReign jar. Existing configurations can be kept.
Confirm "AxAuctions pre-sale egg protection enabled." in the startup log.

Review existing egg listings/collection storage separately. This patch prevents new
AxAuctions listings; it neither deletes existing listings nor returns stored eggs.

## Verification

11 regression checks cover ordinary item actions while carrying the egg, egg-transfer
cancellation, and AxAuctions rejecting eggs/bundles while accepting ordinary items.
Paper integration checks dispatch carrier commands and virtual-menu events through the
registered listeners and verify they remain uncancelled with the egg still carried.

Sources:
- https://github.com/Artillex-Studios/AxAuctionsAPI/blob/master/src/main/java/com/artillexstudios/axauctions/api/events/AxAuctionsPreSellEvent.java
- https://docs.artillex-studios.com/axauctions-configuration.html
