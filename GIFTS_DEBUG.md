# Why the Android app showed no gifts

## Diagnosis

1. **Where the iOS app gets gift data.** Everything is bundled with the app. Nothing is downloaded at build time
   or at run time, and there is no Git LFS (`.gitattributes` does not exist).
   - Collection list, prices, limits and supply are hard-coded in `Flux/Features/Gifts/NFT/NFTCollection.swift`
     (`NFTCollections.configs`): Plush Pepe 5000 stars / limit 100 / supply 2850, Durov's Cap 25000 / 100 / 6100,
     Precious Peach 10000 / 150 / 3400, Heart Locket 15000 / 100 / 1500, Astral Shard 7500 / 200 / 4200.
     Upgrade price is 250 stars (`GiftCatalog.upgradePrice`).
   - Per collection: a JSON file (`gift`, `original`, `patternAtlas {file, cell, columns}`, `models[]`,
     `backdrops[]` with centre/edge/pattern/text colours, `patterns[]`, all with `rarityPermille`), built earlier
     from https://cdn.changes.tg/gifts (`models/<Gift>/models.json`, `backdrops/<Gift>/backdrops.json`,
     `patterns/<Gift>/patterns.json`).
   - Files: `Flux/Resources/NFT/<collection>/` holds `nft_<collection>.json`, one `<prefix>_assets.bin` pack
     (`pack.entries`: `"<file>.png"` / `"<file>.tgs"` -> `[offset, length]`) and `<prefix>_patterns_atlas.png`
     (96 px cells, 20 columns). `Flux/Resources/PlushPepe/` holds `plush_pepe.json`, 50+1 model `.tgs`, 50+1
     model `.png` (256 px) and `pp_patterns_atlas.png`. No custom-emoji or documents JSON is used by the iOS app.
2. **What is in the Android repository.** All of these files are present in `Flux/Resources` (copied 1:1 from
   the iOS repository, same blob SHAs, real content, not LFS pointers). `.gitignore` does not exclude them.
3. **Why the shop was empty.** The files were never packaged into the APK and the Android code had no gift
   implementation yet: the "Send a gift" row only showed a toast. So the cause was missing code plus missing asset
   wiring, not missing files.
4. **Formats.** Models: `.tgs` = gzip-compressed Lottie JSON (decompressed with `GZIPInputStream`, loaded with
   `LottieCompositionFactory.fromJsonInputStreamSync`), static previews: 256 px PNG. Patterns: cells of a PNG atlas
   (decoded per cell with `BitmapRegionDecoder`). Backdrops: colours from the JSON.

## Fix

- `app/build.gradle.kts`: `copyGiftAssets` copies `Flux/Resources/NFT/**` and `Flux/Resources/PlushPepe/**`
  (or `ios/Flux/Resources`, if the iOS project is moved) into `build/generated/giftAssets/gifts`, which is an
  assets source dir. `verifyGiftAssets` runs before asset merging, prints a `Gift assets` notice in the workflow
  with per-folder and per-collection counts, and fails the build if packs, atlases or models are missing.
- `.bin` and `.tgs` are stored uncompressed in the APK so pack ranges are read directly.
- `com.flux.app.gifts.Nft` loads the collections and logs (tag `FluxGifts`) every stage: JSON read, parsed counts,
  pack registration, missing files. Settings -> Advanced shows the loaded counts in debug builds.
