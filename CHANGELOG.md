# Changelog

<!--
「## <バージョン>」の節に、そのバージョンの更新履歴を書きます。見出しは gradle.properties の mod_version と
同じ文字列にしてください。0.2.1 までの履歴は公開先の各バージョンのページにあります。
-->

## 0.2.2

- Fixed ammo disappearing when it is returned to a Wireless Ammo Box (unloading a gun in TaCZ 1.2.0+, or filling the box from an Ammo Storage block). Returned ammo is now inserted into the linked Refined Storage network; anything the network cannot accept is dropped at the player's position.
- The Wireless Ammo Box no longer supplies ammo when its energy has run out. Charge it to use it again.
- Fixed a possible crash on clients connected to a dedicated server when the Wireless Ammo Box updates its ammo count.
- TaCZ and Refined Storage are now declared as required dependencies, so a missing one is reported on startup instead of causing a crash.
- Confirmed compatibility with TaCZ 1.2.0-hotfix2 (development environment now builds against it).
