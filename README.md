# ModLang Universal 0.5.1

Translate mods inside Minecraft. ModLang checks the community cache, translates missing strings locally and activates a resource pack.

[ModLang website](https://modlang.qzz.io)

## Development

Shared Java sources live in src/modlang. The local translation worker is engine/translate.py. Loader selection lives in multi/Select.java. Changes to multi/gen are overwritten by the adapter generator.

## Windows build notes

The scripts depend on a prepared local environment. Minecraft binaries, mappings and third-party runtimes are excluded.

1. Install Node.js, JDK 25 and the CurseForge Minecraft profiles for NeoForge 21.1.269 and Forge 47.4.20.
2. Extract engine.zip from the 0.5.1 release JAR into resources/ or run python repack.py after populating engine/ with embedded Python 3.12 x64, CTranslate2 4.6.0, NumPy 2.2.6, PyYAML 6.0.2 and SentencePiece 0.2.1.
3. Run node build.cjs to compile the shared classes.
4. In multi/ supply named20/ and named/ with mapped 1.20.1 and 1.21.1 client classes, the 26.1, 26.2 and 26.4.1 client API jars named VERSION-api.jar, Tiny Remapper as tiny.jar and mappings fab20.tiny, fab21.tiny and forge20.tiny.
5. From multi/ run the following commands.

    node make.cjs fab20 fab21 forge20 forge21 v261 v262 v264
    node pack.cjs

All rights reserved. Third-party dependencies retain their respective licenses.

Copyright (c) 2026 Aleeq / alejoo930_. All Rights Reserved.

You MAY:
- Download and play this mod, in singleplayer or on servers.
- Include it in modpacks, as long as the file is downloaded from the official page or the modpack gives credit and a link to it.
- Make videos and streams with it, including monetized ones.

You MAY NOT, without written permission:
- Reupload or redistribute the mod on other sites.
- Sell it or put it behind a paywall.
- Publish modified versions or ports.
- Reuse its code, textures, models or sounds.
- Claim it as your own.
