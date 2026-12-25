#!/usr/bin/env bash
# Draws assets/banner.png and assets/banner.gif with the engine in this checkout.
# Run it inside `flox activate`; it also needs ffmpeg.
set -euo pipefail
cd "$(dirname "$0")/../.."
root="$PWD"
work="$root/build/banner"
src="$root/assets/banner"
rm -rf "$work"
mkdir -p "$work"/{classes,res,lang,starters,projects}

# Old jars go first, so the two found below are this checkout's whatever its version is.
rm -rf packages/java/transmute-{core,cli}/build/libs
./gradlew -q :transmute-cli:jar
engine="$(echo "$root"/packages/java/transmute-core/build/libs/*.jar)"
cli="$(echo "$root"/packages/java/transmute-cli/build/libs/*.jar)"

javac -nowarn -d "$work/classes" -cp "$engine" \
  "$src"/{Art,Banner,Kit,Make,Scenes,SheetArt}.java "$src/ports/Five.java"
cp "$src/village.properties" "$work/res/"
java -Djava.awt.headless=true -cp "$work/classes" Make "$work/res"

# The three starters, exactly as the command line creates them.
for name in basic platformer rpg; do
  project="$work/projects/$name"
  mkdir -p "$project/classes"
  (cd "$project" && java -cp "$cli:$engine" games.transmute.cli.TransmuteCLI \
    new my-game -t "$name" -y >/dev/null)
  javac -nowarn -d "$project/classes" -cp "$engine" \
    "$project"/my-game/src/main/java/com/example/mygame/*.java "$src/Starter.java"
  java -Djava.awt.headless=true \
    -cp "$project/classes:$project/my-game/src/main/resources:$engine" \
    Starter "$name" "$work/starters/$name" >"$project/run.log"
done

# One game file, played by each of the five language ports.
cp "$src/ports/gamespec.properties" "$work/lang/"
java -Djava.awt.headless=true -cp "$work/classes:$engine" Five "$work/lang" >"$work/five-java.log"
python3 "$src/ports/five.py" "$root" "$work/lang"
bun "$src/ports/five.mts" "$work/lang" javascript
bun "$src/ports/five.mts" "$work/lang" typescript
# Compiled directly: CMake's generated makefiles fail in a folder whose path has a space.
cc -std=c11 -Ipackages/c/include packages/c/src/*.c "$src/ports/five.c" -o "$work/five-c" -lm
"$work/five-c" "$work/lang/gamespec.properties" "$work/lang/c.bin"

# The banner game pipes its frames to ffmpeg through descriptor 3; its log stays on stdout.
java -Djava.awt.headless=true -cp "$work/classes:$work/res:$engine" \
  Banner "$work" /dev/fd/3 3>&1 >"$work/banner.log" |
  ffmpeg -v error -y -f rawvideo -pixel_format bgra -video_size 1600x888 -framerate 12 -i - \
    -c:v ffv1 "$work/frames.mkv"

# Frame 64 is the village of the Worlds scene.
ffmpeg -v error -y -i "$work/frames.mkv" -vf "select='eq(n,64)',format=rgb24" \
  -frames:v 1 assets/banner.png
ffmpeg -v error -y -i "$work/frames.mkv" -filter_complex \
  "format=rgb24,split[a][b];[a]palettegen=max_colors=255:stats_mode=full[p];[b][p]paletteuse=dither=none:diff_mode=rectangle" \
  -loop 0 assets/banner.gif
ls -l assets/banner.png assets/banner.gif
