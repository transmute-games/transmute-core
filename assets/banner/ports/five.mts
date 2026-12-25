import { readFileSync, writeFileSync } from "node:fs";
import {
	Game,
	GameHarness,
	GameSpec,
	toPixelInt,
} from "../../../packages/typescript/src/index.ts";
const dir = process.argv[2];
const spec = GameSpec.parse(readFileSync(dir + "/gamespec.properties", "utf8"));
class G extends Game {
	init() {
		this.world = spec.createWorld().withSolidColor(toPixelInt(82, 100, 71));
		this.t = 0;
	}
	update() {
		const p = this.world.findActor("player"),
			t = this.t++ % 96,
			d = t < 32 ? [2, 0] : t < 48 ? [0, 2] : t < 80 ? [-2, 0] : [0, -2];
		if (!p.tryMove(d[0], d[1])) throw new Error("blocked");
	}
	render() {
		this.world.render(this.context);
	}
}
const h = new GameHarness(() => new G(spec.width, spec.height)),
	out = [];
for (let i = 0; i < 96; i++) {
	h.step(1);
	out.push(Buffer.from(Uint32Array.from(h.renderer().pixels).buffer));
}
writeFileSync(dir + "/typescript.bin", Buffer.concat(out));
