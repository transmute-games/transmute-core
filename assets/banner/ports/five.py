import struct
import sys

sys.path.insert(0, sys.argv[1] + "/packages/python/src")
from transmute import Game, GameHarness, GameSpec  # noqa: E402
from transmute.world import to_pixel_int  # noqa: E402

SPEC = GameSpec.load(sys.argv[2] + "/gamespec.properties")


class Five(Game):
    def init(self):
        self.world = SPEC.create_world().with_solid_color(to_pixel_int(82, 100, 71))
        self.tick = 0

    def update(self):
        player = self.world.find_actor("player")
        t = self.tick % 96
        dx, dy = (2, 0) if t < 32 else (0, 2) if t < 48 else (-2, 0) if t < 80 else (0, -2)
        assert player.try_move(dx, dy), "blocked"
        self.tick += 1

    def render(self):
        self.world.render(self.context)


with open(sys.argv[2] + "/python.bin", "wb") as out:
    with GameHarness(lambda: Five(SPEC.width, SPEC.height)) as harness:
        for _ in range(96):
            harness.step(1)
            out.write(struct.pack(f"<{88 * 56}I", *harness.renderer().pixels))
