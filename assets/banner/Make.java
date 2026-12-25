import java.io.ByteArrayInputStream;
import java.io.File;

import javax.sound.sampled.AudioFileFormat;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;

/** Writes the files the banner loads, so that no binary drawing source is committed. */
public class Make {
    public static void main(String[] args) throws Exception {
        File res = new File(args[0]);
        Kit.writeFont(new File(res, "fonts/font.png"));
        SheetArt.writeSheet(new File(res, "images/sheet.png"));

        // Silent: the Sound scene shows what the engine was asked to play, and drawing the banner
        // must not make a noise.
        AudioFormat format = new AudioFormat(44100, 16, 1, true, false);
        File coin = new File(res, "audio/coin.wav");
        coin.getParentFile().mkdirs();
        AudioSystem.write(
                new AudioInputStream(new ByteArrayInputStream(new byte[8820]), format, 4410),
                AudioFileFormat.Type.WAVE,
                coin);
    }
}
