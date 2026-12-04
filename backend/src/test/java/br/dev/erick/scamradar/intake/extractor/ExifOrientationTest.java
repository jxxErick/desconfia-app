package br.dev.erick.scamradar.intake.extractor;

import static org.assertj.core.api.Assertions.assertThat;

import br.dev.erick.scamradar.testing.TestFiles;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

/** Photos taken with the phone sideways reach the code reader and the OCR the right way up. */
class ExifOrientationTest {

    @Test
    void aPhotoComesTheWayTheCameraSaysIsUp() throws IOException {
        byte[] photo = withOrientation(TestFiles.jpeg(TestFiles.blank(40, 20)), 6, true);

        var upright = Pictures.read(photo);

        assertThat(upright.getWidth()).isEqualTo(20);
        assertThat(upright.getHeight()).isEqualTo(40);
    }

    @Test
    void readsTheOrientationInBothByteOrders() {
        byte[] jpeg = TestFiles.jpeg(TestFiles.blank(8, 8));

        assertThat(ExifOrientation.of(withOrientation(jpeg, 8, true))).isEqualTo(8);
        assertThat(ExifOrientation.of(withOrientation(jpeg, 3, false))).isEqualTo(3);
        assertThat(ExifOrientation.of(jpeg)).isEqualTo(ExifOrientation.UPRIGHT);
        assertThat(ExifOrientation.of(TestFiles.png(TestFiles.blank(8, 8)))).isEqualTo(ExifOrientation.UPRIGHT);
    }

    @Test
    void brokenMetadataMeansUpright() {
        byte[] jpeg = withOrientation(TestFiles.jpeg(TestFiles.blank(8, 8)), 6, true);

        assertThat(ExifOrientation.of(Arrays.copyOf(jpeg, 20))).isEqualTo(ExifOrientation.UPRIGHT);
        assertThat(ExifOrientation.of(new byte[] {(byte) 0xFF, (byte) 0xD8})).isEqualTo(ExifOrientation.UPRIGHT);
    }

    @Test
    void turnsTheRightWay() {
        var picture = TestFiles.blank(4, 2);
        picture.setRGB(0, 0, 0x000000);

        // 6: a quarter clockwise, the top-left corner goes to the top-right
        assertThat(ExifOrientation.upright(picture, 6).getRGB(1, 0) & 0xFFFFFF).isZero();
        // 8: a quarter counterclockwise, it goes to the bottom-left
        assertThat(ExifOrientation.upright(picture, 8).getRGB(0, 3) & 0xFFFFFF).isZero();
        // 3: half a turn, it goes to the bottom-right
        assertThat(ExifOrientation.upright(picture, 3).getRGB(3, 1) & 0xFFFFFF).isZero();
        // mirrored photos stay as they are
        assertThat(ExifOrientation.upright(picture, 2)).isSameAs(picture);
    }

    // an APP1 segment with a TIFF header and one entry, the orientation, right after the start of the JPEG
    private static byte[] withOrientation(byte[] jpeg, int orientation, boolean bigEndian) {
        ByteBuffer tiff = ByteBuffer.allocate(26).order(bigEndian ? ByteOrder.BIG_ENDIAN : ByteOrder.LITTLE_ENDIAN);
        tiff.put(bigEndian ? new byte[] {'M', 'M'} : new byte[] {'I', 'I'})
                .putShort((short) 42)
                .putInt(8)
                .putShort((short) 1)
                .putShort((short) 0x0112)
                .putShort((short) 3)
                .putInt(1)
                .putShort((short) orientation)
                .putShort((short) 0)
                .putInt(0);
        byte[] exif = {'E', 'x', 'i', 'f', 0, 0};
        int length = 2 + exif.length + tiff.capacity();
        var out = new ByteArrayOutputStream();
        out.write(0xFF);
        out.write(0xD8);
        out.write(0xFF);
        out.write(0xE1);
        out.write(length >> 8);
        out.write(length & 0xFF);
        out.writeBytes(exif);
        out.writeBytes(tiff.array());
        out.write(jpeg, 2, jpeg.length - 2);
        return out.toByteArray();
    }
}
