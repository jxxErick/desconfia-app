package br.dev.erick.scamradar.intake.extractor;

import br.dev.erick.scamradar.analysis.spi.CodeFormat;
import br.dev.erick.scamradar.analysis.spi.DecodedCode;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.Binarizer;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.DecodeHintType;
import com.google.zxing.FormatException;
import com.google.zxing.LuminanceSource;
import com.google.zxing.NotFoundException;
import com.google.zxing.Result;
import com.google.zxing.common.GlobalHistogramBinarizer;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.multi.qrcode.QRCodeMultiReader;
import com.google.zxing.oned.ITFReader;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

/**
 * Reads QR codes (Pix, links) and the bars of a boleto (Interleaved 2 of 5, 44 digits) from a picture with ZXing
 * (RF03). Two binarizers: the local one finds QR codes in photos, the global one is kinder to thin bars.
 */
final class CodeReader {

    static final int BOLETO_DIGITS = 44;

    private static final List<Function<LuminanceSource, Binarizer>> LOCAL_FIRST =
            List.of(HybridBinarizer::new, GlobalHistogramBinarizer::new);
    private static final List<Function<LuminanceSource, Binarizer>> GLOBAL_FIRST =
            List.of(GlobalHistogramBinarizer::new, HybridBinarizer::new);

    private static final Map<DecodeHintType, Object> QR_HINTS =
            Map.of(DecodeHintType.TRY_HARDER, true, DecodeHintType.CHARACTER_SET, "UTF-8");
    // only the 44 digits of a boleto: shorter ITF runs are noise; TRY_HARDER also tries the picture turned sideways
    private static final Map<DecodeHintType, Object> BARS_HINTS = Map.of(
            DecodeHintType.TRY_HARDER,
            true,
            DecodeHintType.POSSIBLE_FORMATS,
            List.of(BarcodeFormat.ITF),
            DecodeHintType.ALLOWED_LENGTHS,
            new int[] {BOLETO_DIGITS});

    private CodeReader() {}

    static List<DecodedCode> read(BufferedImage image) {
        LuminanceSource source = GrayLuminanceSource.of(image);
        var codes = new LinkedHashSet<DecodedCode>();
        codes.addAll(qrCodes(source));
        boletoBars(source).ifPresent(codes::add);
        return List.copyOf(codes);
    }

    private static List<DecodedCode> qrCodes(LuminanceSource source) {
        for (Function<LuminanceSource, Binarizer> binarizer : LOCAL_FIRST) {
            try {
                Result[] results =
                        new QRCodeMultiReader().decodeMultiple(new BinaryBitmap(binarizer.apply(source)), QR_HINTS);
                return Arrays.stream(results)
                        .map(result -> new DecodedCode(CodeFormat.QR_CODE, result.getText()))
                        .toList();
            } catch (NotFoundException e) {
                // none with this binarizer: try the next one
            }
        }
        return List.of();
    }

    private static Optional<DecodedCode> boletoBars(LuminanceSource source) {
        for (Function<LuminanceSource, Binarizer> binarizer : GLOBAL_FIRST) {
            try {
                Result result = new ITFReader().decode(new BinaryBitmap(binarizer.apply(source)), BARS_HINTS);
                if (result.getText().length() == BOLETO_DIGITS) {
                    return Optional.of(new DecodedCode(CodeFormat.ITF, result.getText()));
                }
            } catch (NotFoundException | FormatException e) {
                // no bars with this binarizer: try the next one
            }
        }
        return Optional.empty();
    }
}
