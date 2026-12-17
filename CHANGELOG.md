# Changelog

<!--
「## <バージョン>」の節に、そのバージョンの更新履歴を書きます。見出しは gradle.properties の mod_version と
同じ文字列にしてください。0.2.1 までの履歴は公開先の各バージョンのページにあります。
-->

## Unreleased

- Ported to Minecraft 1.21.1 (NeoForge) and Refined Storage 2. Requires Refined Storage 2.0.4 or later (developed against 2.0.9) and TaCZ 1.2.0 or later.
- Binding now works like Refined Storage 2's Wireless Grid: use the Wireless Ammo Box on any storage network device to bind it (sneak while using it on devices that open a screen, such as the Controller). The range is decided by the network's Wireless Transmitters, so Range Upgrades and the Creative Range Upgrade apply.
- The Infinity Card and Dimension Card of RS Infinity Booster (2.0.0 for NeoForge 1.21.1) work with the Wireless Ammo Box without any extra setup.
- Energy is stored the same way as the Wireless Grid's, and the capacity follows Refined Storage's `wirelessGrid.energyCapacity` setting (1000 by default). If Refined Storage is configured not to require energy, the Wireless Ammo Box works without being charged.
- The Wireless Ammo Box now tells you when it is not bound to a network, separately from "network not found or out of range".
- The recipe accepts a Controller and a Wireless Transmitter of any color.

## 0.2.2

- Fixed ammo disappearing when it is returned to a Wireless Ammo Box (unloading a gun in TaCZ 1.2.0+, or filling the box from an Ammo Storage block). Returned ammo is now inserted into the linked Refined Storage network; anything the network cannot accept is dropped at the player's position.
- The Wireless Ammo Box no longer supplies ammo when its energy has run out. Charge it to use it again.
- Fixed a possible crash on clients connected to a dedicated server when the Wireless Ammo Box updates its ammo count.
- TaCZ and Refined Storage are now declared as required dependencies, so a missing one is reported on startup instead of causing a crash.
- Confirmed compatibility with TaCZ 1.2.0-hotfix2 (development environment now builds against it).
