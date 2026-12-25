#include "transmute.h"
#include <stdio.h>

/* Arguments: the game file, then where the frames go. */
int main(int argc, char **argv) {
    if (argc != 3) return 1;
    TmGameSpec *spec = tm_gamespec_load(argv[1]);
    TmWorld *world = tm_gamespec_create_world(spec);
    tm_world_set_solid_color(world, tm_pixel(82, 100, 71, 255));
    TmContext *context = tm_context_create(88, 56);
    TmActor *player = tm_world_find_actor(world, "player");
    FILE *out = fopen(argv[2], "wb");
    if (!out) return 1;

    for (int t = 0; t < 96; t++) {
        int dx = t < 32 ? 2 : t < 48 ? 0 : t < 80 ? -2 : 0;
        int dy = t < 32 ? 0 : t < 48 ? 2 : t < 80 ? 0 : -2;
        if (!tm_actor_try_move(player, dx, dy)) return 1;
        tm_world_render(world, context);
        for (int y = 0; y < 56; y++) {
            for (int x = 0; x < 88; x++) {
                uint32_t pixel = tm_context_get_pixel(context, x, y);
                fwrite(&pixel, 4, 1, out);
            }
        }
    }
    return fclose(out) != 0;
}
