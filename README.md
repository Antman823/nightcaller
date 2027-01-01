# Night Caller (v0.2) - Spigot 1.21.11, 1-6 players

## 1. Get the plugin jar (free, no software needed)
1. Unzip this project. Make a new repository on github.com and upload its contents (pom.xml must be at the top level).
2. Web uploads can skip hidden folders. If there is no `.github` folder in the repo, use Add file > Create new file,
   name it `.github/workflows/build.yml` and paste in the contents of that file.
3. Open the Actions tab, open the finished "Build plugin" run and download `NightCaller-jar`. Unzip it.
If the run fails (red cross), copy the error lines and send them back to Claude.

## 2. Install on your host
1. In the hosting panel choose Spigot, version 1.21.11 (Java 21).
2. Upload `NightCaller.jar` into `/plugins`.
3. Resource pack: upload `NightCaller-ResourcePack.zip` to your GitHub repo, copy the direct "raw" download link
   (the repo must be public), and in `server.properties` set:
       resource-pack=<that link>
       resource-pack-sha1=<SHA1 below>
       require-resource-pack=true
4. Restart. The first start builds the map in a new world called `nightcaller` (no world files needed).

## 3. Play
Everyone types `/horror join`, then one person types `/horror start`.
`/horror` opens the menu, `/horror leave` quits. Operators: `/horror stop`, `/horror rebuild`.
Raise your client's "Friendly Creatures / Hostile Creatures" volume to hear the sounds.

## What is in this build
Opening cutscene, voting dialogue, story with a refusal path, puzzles, 3 endings.
Monsters: Hollow (sight and sprinting), Crawler (blind: CROUCH), Still One (moves only when nobody looks).
Full-screen jumpscares, "don't turn around", mimic chat messages, blackouts, footsteps, music box,
apparitions, graveyard, abandoned house, holding cells.
Already built the v0.1 map? It rebuilds itself on first start.
Warning for players: sudden loud sounds and flashing darkness.

## Not in this build yet
Voiced dialogue, full music score, separate ready button, custom-textured menus, detailed interiors.

## Testing status
NOT yet compiled against Spigot and NOT yet run on a server. Expect to fix some bugs on first launch.

SHA1: c145d22a63825ca6889754aad255709eb20efbe1
