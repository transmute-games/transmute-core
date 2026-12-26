# 🧙🏼 Transmute CLI

Command-line tool for scaffolding new Transmute Core game projects.

## Installation

### Quick Install (Recommended)

#### Unix/macOS

```bash
curl -fsSL https://raw.githubusercontent.com/transmute-games/transmute-core/master/scripts/install-cli.sh | sh
```

#### Windows (PowerShell)

```powershell
irm https://raw.githubusercontent.com/transmute-games/transmute-core/master/scripts/install-cli.ps1 | iex
```

The installer will:

- Download the latest CLI release
- Install to `~/.local/bin` (Unix/macOS) or `%USERPROFILE%\bin` (Windows)
- Guide you through PATH setup if needed

### Manual Installation

1. Download the latest release from [GitHub Releases](https://github.com/transmute-games/transmute-core/releases)
2. Download `transmute-cli.jar` and the appropriate wrapper script:
   - Unix/macOS: `transmute`
   - Windows: `transmute.bat`
3. Place them in a directory on your PATH (e.g., `~/.local/bin`)
4. Make the script executable (Unix/macOS only): `chmod +x transmute`

### Install Specific Version

```bash
# Unix/macOS
curl -fsSL https://raw.githubusercontent.com/transmute-games/transmute-core/master/scripts/install-cli.sh | \
  TRANSMUTE_CLI_VERSION=1.0.9 sh

# Windows PowerShell
$env:TRANSMUTE_CLI_VERSION="1.0.9"; irm https://raw.githubusercontent.com/transmute-games/transmute-core/master/scripts/install-cli.ps1 | iex
```

### For Contributors

If you're developing the CLI itself:

```bash
# From the monorepo root
./gradlew :transmute-cli:install

# Or build the fat JAR manually
./gradlew :transmute-cli:fatJar
java -jar packages/java/transmute-cli/build/libs/transmute-cli-1.0.0-all.jar new my-game
```

## Usage

After installation, use the `transmute` command directly:

### Create a New Project

Interactive mode (recommended):

```bash
transmute new my-game
```

Where nothing can answer its questions, such as in a script, the CLI uses their defaults.

Non-interactive with defaults:

```bash
transmute new my-game -y
```

Specify a template:

```bash
transmute new my-game --template platformer
```

### Available Commands

```text
transmute new <project-name> [options]   Create a new project
transmute templates                      List available templates
transmute help                           Show help message
transmute version                        Show version information
```

### Options

- `-t, --template <name>` - Specify template (default: basic)
- `-y, --no-interactive` - Skip interactive prompts

## Available Templates

### basic

Minimal game with simple rendering. Good starting point for any game type.

**Includes:**

- Basic game loop setup
- Simple rendering example
- Project structure with build configuration

### platformer

2D platformer with physics and collision detection.

**Includes:**

- Player class with jump mechanics
- Platform class for level geometry
- Gravity and collisions with the platforms, from the engine's `Body2D`

### rpg

Top-down RPG with tile-based maps.

**Includes:**

- Player class that walks with WASD or the arrow keys and stops at walls
- Tile map with walls, from `gamespec.properties` and the engine's `World`
- Camera that follows the player

## Project Structure

Generated projects follow this structure:

```text
my-game/
├── build.gradle           # Build configuration
├── settings.gradle        # Gradle settings
├── gradlew               # Gradle wrapper (Unix)
├── gradlew.bat           # Gradle wrapper (Windows)
├── gradle/
│   └── wrapper/
│       ├── gradle-wrapper.jar
│       └── gradle-wrapper.properties
├── libs/                  # The engine this game was made with
├── src/
│   ├── main/
│   │   ├── java/
│   │   │   └── com/example/mygame/
│   │   │       └── Game.java
│   │   └── resources/    # Assets go here
├── README.md
└── .gitignore
```

## Building Generated Projects

After generating a project:

```bash
cd my-game

# Build
./gradlew build

# Run
./gradlew run

# Create a zip to share
./gradlew distZip
```

The zip is saved in `build/distributions/`. To play, unpack it and run `bin/my-game`, or `bin\my-game.bat` on Windows. Players need Java 17 or higher, but not Gradle or the engine.

## Requirements

- Java 17 or higher
- Internet connection the first time a game runs (its Gradle wrapper downloads Gradle)

You do not need Gradle installed. Every new game carries its own Gradle wrapper and the Transmute Core engine it was made with, so keep `gradlew`, `gradlew.bat`, `gradle/` and `libs/` with the project.

## Development

### Building the CLI

```bash
# From monorepo root
./gradlew :transmute-cli:build

# Create distributable JAR
./gradlew :transmute-cli:dist
```

### Testing

```bash
# Generate a test project
transmute new test-game -y

# Build and run it
cd test-game
./gradlew run
```

## Examples

### Create a Basic Game

```bash
transmute new pong -t basic
cd pong
# Edit src/main/java/com/example/pong/Game.java
./gradlew run
```

### Create a Platformer

```bash
transmute new super-jump -t platformer
cd super-jump
# Implement platformer logic using Player and Platform classes
./gradlew run
```

### Create an RPG

```bash
transmute new quest -t rpg
cd quest
# Edit the map in src/main/resources/gamespec.properties
# Edit the player in src/main/java/com/example/quest/Player.java
./gradlew run
```

## Uninstallation

```bash
./gradlew :transmute-cli:uninstall
```

## Troubleshooting

### "Command not found: transmute"

1. Make sure you've installed the CLI:

   ```bash
   ./gradlew :transmute-cli:install
   ```

2. Verify the install directory is in your PATH:

   ```bash
   # Check current PATH
   echo $PATH  # Unix/macOS
   echo %PATH%  # Windows
   ```

3. If not in PATH, add it to your shell configuration:

   ```bash
   # Bash/Zsh (~/.bashrc or ~/.zshrc)
   export PATH="$PATH:$HOME/.local/bin"

   # Fish (~/.config/fish/config.fish)
   set -U fish_user_paths $HOME/.local/bin $fish_user_paths
   ```

4. Reload your shell:

   ```bash
   source ~/.bashrc  # or ~/.zshrc
   # Or just open a new terminal
   ```

### "gradle: not found" or "Could not find games.transmute:transmute-core"

The game was made with CLI 1.0.6 or earlier, which left out the Gradle wrapper and the engine. Install the latest CLI, make a new game, and copy your `src/` folder into it.

If a newer game reports the second message, its `libs/` folder is missing. Copy it from another new game.

### Permission Denied (gradlew)

Make gradlew executable:

```bash
chmod +x gradlew
```

## License

PolyForm Shield 1.0.0 - See [LICENSE](../../../LICENSE) for details.
