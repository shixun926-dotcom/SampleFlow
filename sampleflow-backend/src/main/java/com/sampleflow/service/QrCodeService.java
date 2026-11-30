package com.sampleflow.service;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.MultiFormatWriter;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;

/**
 * 二维码生成服务（ZXing）
 */
@Service
public class QrCodeService {

    @Value("${sampleflow.qr.base-url}")
    private String baseUrl;

    /**
     * 生成样品二维码，返回 Base64 编码的 PNG 图片
     */
    public String generateBase64(String qrToken) {
        String content = baseUrl + qrToken;
        try {
            Map<EncodeHintType, Object> hints = new HashMap<>();
            hints.put(EncodeHintType.MARGIN, 1);
            hints.put(EncodeHintType.CHARACTER_SET, "UTF-8");
            BitMatrix matrix = new MultiFormatWriter()
                    .encode(content, BarcodeFormat.QR_CODE, 300, 300, hints);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            MatrixToImageWriter.writeToStream(matrix, "PNG", out);
            return "data:image/png;base64," + Base64.getEncoder().encodeToString(out.toByteArray());
        } catch (Exception e) {
            throw new RuntimeException("二维码生成失败", e);
        }
    }

    /**
     * 生成随机的二维码标识（不直接暴露样品 ID）
     */
    public String generateToken() {
        return java.util.UUID.randomUUID().toString().replace("-", "");
    }
}
