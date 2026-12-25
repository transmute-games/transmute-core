# Shared brand assets

The controller mark, social image and README banner belong to Transmute Core.

- `logo.svg` and `favicon.svg`: scalable controller mark.
- `og-image.svg`: editable social composition.
- `og-image.png`: 1200 × 630 social preview for platforms that require raster images.
- `banner.gif`: the README banner, 1600 × 888 and moving.
- `banner.png`: one frame of it, shown to people who ask for less motion.
- `banner/`: the source that draws both.

The website build copies these files to `website/public/`. The README references this directory. After editing the social SVG, regenerate the PNG from the repository root:

```bash
bun -e 'import sharp from "sharp"; await sharp("assets/og-image.svg").png().toFile("assets/og-image.png")'
```

The banner is a game built on the engine in this checkout. Edit `banner/`, then redraw both files from the repository root, inside `flox activate`, with [ffmpeg](https://ffmpeg.org/download.html) installed:

```bash
bash assets/banner/draw.sh
```

The script also records the three starters that the command line creates and one program in each of the five languages, so the banner shows what the current code draws. Its characters, tiles and lettering are original art, drawn by `banner/SheetArt.java` and `banner/Kit.java`. The banner's colors are ink `#0e1611`, panel `#17231a`, leaf `#b7d99e` and gold `#f2d77e`; the README badges use panel and leaf.

The website's palette is paper `#f7f7f2`, ink `#292b25`, sage `#eceee5`, and green `#526447`. Keep the logo proportions intact. Font and icon notices are in [third-party licenses](../THIRD_PARTY_LICENSES.md).
