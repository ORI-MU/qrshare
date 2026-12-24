package com.qrshare.service;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import com.qrshare.config.AppProperties;
import org.springframework.stereotype.Service;
import java.io.ByteArrayOutputStream;
import java.util.Map;
@Service
public class QrImageService {
    private final AppProperties props;
    public QrImageService(AppProperties props) { this.props = props; }
    public String shareUrl(String token) {
        String base = props.getBaseUrl() == null ? "" : props.getBaseUrl().trim();
        while (base.endsWith("/")) base = base.substring(0, base.length() - 1);
        return base + "/s/" + token;
    }
    public byte[] png(String token, int size) {
        try {
            BitMatrix matrix = new QRCodeWriter().encode(shareUrl(token), BarcodeFormat.QR_CODE, size, size, Map.of(
                    EncodeHintType.CHARACTER_SET, "UTF-8",
                    EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.H,
                    EncodeHintType.MARGIN, 1));
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            MatrixToImageWriter.writeToStream(matrix, "PNG", out);
            return out.toByteArray();
        } catch (Exception e) { throw new IllegalStateException("生成二维码图片失败", e); }
    }
}
