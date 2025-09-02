package com.pdfExtractor.demo.service.impl;

import com.pdfExtractor.demo.dto.ExtractDTO;
import com.pdfExtractor.demo.service.ExtractService;
import net.sourceforge.tess4j.ITesseract;
import net.sourceforge.tess4j.Tesseract;
import net.sourceforge.tess4j.TesseractException;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.io.RandomAccessRead;
import org.apache.pdfbox.io.RandomAccessReadBuffer;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.text.Normalizer;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * PDF에서 사업자등록증 정보를 추출하는 서비스 구현.
 * - 1차: PDFBox로 텍스트 추출
 * - 2차: 텍스트 빈약 시 Tess4J(OCR) 폴백
 * - 추출 결과를 DTO(등록번호/법인명/대표자/법인등록번호/본점소재지/업태/종목)로 파싱
 *
 *
 */
@Service
public class ExtractServiceImpl implements ExtractService {

    /* ============================== Config ============================== */

    @Value("${app.ocr.tesseract.datapath:C:/Program Files/Tesseract-OCR/tessdata}")
    private String tessDataPath;

    @Value("${app.ocr.tesseract.lang:kor+eng}")
    private String tessLang;

    /* ============================== Consts ============================== */

    private static final int OCR_DPI = 450;               // 300~450 권장
    private static final int MAX_IMG_WIDTH = 2000;        // 과대 이미지 축소 기준
    private static final int MIN_TEXT_LEN = 20;           // 텍스트 PDF 판단 임계치
    private static final int ADDRESS_MAX_LEN = 800;       // 주소 최대 길이
    private static final int ADDRESS_MAX_LINES = 6;       // 주소 최대 라인 수

    // 정규식(미리 컴파일)
    private static final Pattern P_BRC_NO =
            Pattern.compile("등록번호\\s*:\\s*([0-9]{3}-[0-9]{2}-[0-9]{5})");
    private static final Pattern P_REP_NAME =
            Pattern.compile("대표자\\s*:\\s*([\\p{IsHangul}A-Za-z·\\.\\s]{1,40})");
    private static final Pattern P_CORP_NO =
            Pattern.compile("법인등록번호\\s*:\\s*([0-9\\-]{8,20})");

    // 라벨/스톱 키워드
    private static final List<String> LABEL_CORP_NAME =
            Arrays.asList("법인명\\(단체명\\)", "법인명", "상호", "상  호");
    private static final List<String> LABEL_ADDR =
            Arrays.asList("본점 소재지", "본점소재지", "사업장 소재지", "사업장소재지");
    private static final List<String> STOP_COMMON =
            Arrays.asList("사업의 종류", "종류", "업태", "업종", "전자세금", "발급사유",
                    "법인등록번호", "사업자 단위 과세", "대표자", "등록번호", "법인명", "상호");
    private static final List<String> LABEL_BUSI_TYPE = Arrays.asList("업태");
    private static final List<String> LABEL_BUSI_ITEM = Arrays.asList("종목");
    private static final List<String> LABEL_KIND_MERGED = Arrays.asList("사업의 종류", "종류");

    /* ============================== API ============================== */

    @Override
    public ExtractDTO extractPdf(MultipartFile pdfFile) throws Exception {
        String text = extractTextFromPdf(pdfFile);
        String[] lines = text.isBlank() ? new String[0] : text.split("\\R");
        return parseToDto(lines);
    }

    /* ======================= 1) PDF → 텍스트 ======================= */

    /** 텍스트 PDF 우선, 빈약하면 OCR 폴백 */
    private String extractTextFromPdf(MultipartFile pdfFile) throws Exception {
        try (InputStream in = pdfFile.getInputStream();
             RandomAccessRead rar = new RandomAccessReadBuffer(in);
             PDDocument doc = Loader.loadPDF(rar)) {

            String text = extractWithPdfBox(doc);
            if (removeAllSpaces(text).length() >= MIN_TEXT_LEN) return text;

            return extractWithOcr(doc);
        }
    }

    private String extractWithPdfBox(PDDocument doc) throws Exception {
        PDFTextStripper stripper = new PDFTextStripper();
        stripper.setSortByPosition(true);
        String t = stripper.getText(doc);
        return t == null ? "" : t.trim();
    }

    private String extractWithOcr(PDDocument doc) throws Exception {
        ITesseract tess = new Tesseract();
        tess.setDatapath(tessDataPath);
        tess.setLanguage(tessLang);

        PDFRenderer renderer = new PDFRenderer(doc);
        StringBuilder out = new StringBuilder();

        for (int i = 0; i < doc.getNumberOfPages(); i++) {
            BufferedImage page = renderer.renderImageWithDPI(i, OCR_DPI);
            BufferedImage gray = toGray(page);
            page.flush();

            BufferedImage img = downscaleIfTooWide(gray, MAX_IMG_WIDTH);
            if (img != gray) gray.flush();

            try {
                String pageText = tess.doOCR(img);
                if (pageText != null) out.append(pageText).append('\n');
            } catch (TesseractException ignore) {
                // 페이지 단위 실패는 무시
            } finally {
                img.flush();
            }
        }
        return out.toString().trim();
    }

    private BufferedImage toGray(BufferedImage src) {
        BufferedImage gray = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_BYTE_GRAY);
        Graphics2D g = gray.createGraphics();
        g.drawImage(src, 0, 0, null);
        g.dispose();
        return gray;
    }

    private BufferedImage downscaleIfTooWide(BufferedImage img, int maxWidth) {
        if (img.getWidth() <= maxWidth) return img;
        int newW = maxWidth;
        int newH = (int) (img.getHeight() * (newW / (double) img.getWidth()));
        BufferedImage scaled = new BufferedImage(newW, newH, BufferedImage.TYPE_BYTE_GRAY);
        Graphics2D g2 = scaled.createGraphics();
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g2.drawImage(img, 0, 0, newW, newH, null);
        g2.dispose();
        return scaled;
    }

    /* ======================= 2) 텍스트 → DTO ======================= */

    private ExtractDTO parseToDto(String[] ocrLines) {
        ExtractDTO dto = new ExtractDTO();
        if (ocrLines == null || ocrLines.length == 0) return dto;

        String text = normalize(joinLines(ocrLines));

        // (1) 등록번호
        setIfMatch(P_BRC_NO.matcher(text), m -> dto.setBrcNo(m.group(1)));

        // (2) 법인명
        setIfNotBlank(cleanTail(grabSingleLine(text, LABEL_CORP_NAME, STOP_COMMON)), dto::setCorpName);

        // (3) 대표자
        setIfMatch(P_REP_NAME.matcher(text), m -> dto.setRepName(cleanTail(m.group(1))));

        // (4) 법인등록번호
        setIfMatch(P_CORP_NO.matcher(text), m -> dto.setCorpNo(cleanTail(m.group(1))));

        // (5) 본점소재지(멀티라인: 라벨 등장 시 즉시 중단)
        setIfNotBlank(cleanTail(grabMultiline(text, LABEL_ADDR, STOP_COMMON)), dto::setHqAddress);

        // (6) 업태/종목/병합표기
        String typeOnly = grabSingleLine(text, LABEL_BUSI_TYPE, STOP_COMMON);
        String itemOnly = grabSingleLine(text, LABEL_BUSI_ITEM, STOP_COMMON);
        String merged   = grabSingleLine(text, LABEL_KIND_MERGED, STOP_COMMON);

        setIfNotBlank(cleanTail(typeOnly), dto::setBusiType);
        setIfNotBlank(cleanTail(itemOnly), dto::setBusiItem);

        if (isBlank(dto.getBusiType()) && isBlank(dto.getBusiItem()) && merged != null) {
            String[] ti = splitBusiTypeItem(merged); // “…업 …” 기준 분리
            setIfNotBlank(cleanTail(ti[0]), dto::setBusiType);
            setIfNotBlank(cleanTail(ti[1]), dto::setBusiItem);
        }

        trimAll(dto);
        return dto;
    }

    /* ========================= Parsing Helpers ========================= */

    /** 같은 줄: 라벨:값 → 값만 반환 (뒤에 다른 라벨이 붙은 경우 차단) */
    private String grabSingleLine(String text, List<String> labels, List<String> stops) {
        for (String label : labels) {
            Pattern p = Pattern.compile("(" + label + ")\\s*:\\s*([^\\n]+)");
            Matcher m = p.matcher(text);
            if (!m.find()) continue;

            String val = m.group(2).trim();
            for (String stop : stops) {
                val = val.replaceAll("\\b" + stop + "\\b.*$", "").trim();
            }
            if (!val.isEmpty()) return val;
        }
        return null;
    }

    /** 라벨 줄 이후 여러 줄 수집(다음 라벨/키워드 나오면 즉시 중단) */
    private String grabMultiline(String text, List<String> labels, List<String> stopKeywords) {
        for (String raw : labels) {
            String q = Pattern.quote(raw);
            Pattern p = Pattern.compile("(" + q + ")\\s*[:：]\\s*([^\\n]*)");
            Matcher m = p.matcher(text);
            if (!m.find()) continue;

            StringBuilder sb = new StringBuilder(safe(m.group(2)));
            int next = m.end();
            if (next < text.length() && text.charAt(next) == '\n') next++;

            String rest = next >= text.length() ? "" : text.substring(next);
            String[] lines = rest.split("\\n");

            int appended = 0;
            for (String ln : lines) {
                String s = ln.trim();
                if (s.isEmpty()) break;
                if (isStopLine(s, stopKeywords)) break; // ★ 라벨 감지 즉시 중단

                if (sb.length() > 0) sb.append(' ');
                sb.append(s);
                if (++appended >= ADDRESS_MAX_LINES || sb.length() >= ADDRESS_MAX_LEN) break;
            }

            String val = sb.toString().replaceAll(" +", " ").trim();
            if (!val.isEmpty()) return val;
        }
        return null;
    }

    /** 다음 줄이 라벨/차단 키워드인지(공백/전각콜론 변형 고려) */
    private boolean isStopLine(String line, List<String> stops) {
        String norm = removeAllSpaces(line)
                .replace('：', ':')
                .replace("::", ":")
                .replaceAll("^[:]+", "")
                .toLowerCase();

        String[] heads = {
                "대표자:", "등록번호:", "법인등록번호:",
                "사업의종류:", "종류:", "업태:", "업종:",
                "전자세금", "발급사유", "사업자단위과세",
                "법인명:", "상호:"
        };
        for (String h : heads) {
            if (norm.startsWith(removeAllSpaces(h))) return true;
        }
        if (stops != null) {
            for (String kw : stops) {
                String k = removeAllSpaces(kw);
                if (!k.isEmpty() && norm.contains(k)) return true;
            }
        }
        return false;
    }

    /** “정보통신업 소프트웨어개발” → [“정보통신업”, “소프트웨어개발”] */
    private String[] splitBusiTypeItem(String merged) {
        String s = merged == null ? "" : merged.trim().replaceAll(" +", " ");
        if (s.isEmpty()) return new String[]{null, null};

        String[] tokens = s.split("\\s+");
        String type = null;
        StringBuilder item = new StringBuilder();

        for (int i = 0; i < tokens.length; i++) {
            String tk = tokens[i];
            if (type == null && tk.endsWith("업")) {
                type = tk;
                for (int j = i + 1; j < tokens.length; j++) {
                    if (item.length() > 0) item.append(' ');
                    item.append(tokens[j]);
                }
                break;
            }
        }
        if (type == null) return new String[]{null, s};
        String itemStr = item.toString().trim();
        return new String[]{type, itemStr.isEmpty() ? null : itemStr};
    }

    /* ============================ Utilities ============================ */

    /** OCR/유사문자/공백 정리 및 라인 트림 */
    private String normalize(String s) {
        if (s == null) return "";
        String t = Normalizer.normalize(s, Normalizer.Form.NFKC);

        t = t.replace('：', ':').replace('；', ';')
             .replace('（', '(').replace('）', ')')
             .replace('｜', '|').replace('，', ',')
             .replace('‐', '-').replace('–', '-')
             .replace('—', '-').replace('―', '-')
             .replace("본 점 소 재 지", "본점 소재지")
             .replace("본 점 소재지", "본점 소재지")
             .replace("대   표   자", "대표자")
             .replace("싸 염의 종ㅎ", "사업의 종류")
             .replace("밭 글 사 유", "발급사유")
             .replace("신큐시업자", "신규사업자")
             .replace("법인 사업자", "법인사업자");

        t = t.replaceAll("\\s*:\\s*", ": ");
        t = t.replaceAll("[\\t\\f\\r]+", " ").replaceAll(" +", " ");

        StringBuilder sb = new StringBuilder();
        for (String ln : t.split("\\n")) {
            String trimmed = ln.trim();
            if (!trimmed.isEmpty()) sb.append(trimmed).append("\n");
        }
        return sb.toString().trim();
    }

    private String joinLines(String[] lines) {
        if (lines.length == 1) return lines[0] == null ? "" : lines[0];
        StringBuilder sb = new StringBuilder();
        for (String l : lines) sb.append(l == null ? "" : l).append('\n');
        return sb.toString();
    }

    private String removeAllSpaces(String s) {
        return s == null ? "" : s.replaceAll("[\\s\\u00A0\\u2000-\\u200B]+", "");
        // 일반/불가시 공백 모두 제거
    }

    private String safe(String s) { return s == null ? "" : s.trim(); }

    private String cleanTail(String v) {
        if (v == null) return null;
        String s = v.trim();
        s = s.replaceAll("[\\p{Z}\\s]+$", "");       // 끝 공백류
        s = s.replaceAll("[:;|。，．、]+$", "");      // 끝 구두점
        return s.trim();
    }

    private boolean isBlank(String s) { return s == null || s.trim().isEmpty(); }

    private void setIfMatch(Matcher m, java.util.function.Consumer<Matcher> onMatch) {
        if (m.find()) onMatch.accept(m);
    }

    private void setIfNotBlank(String val, java.util.function.Consumer<String> setter) {
        if (!isBlank(val)) setter.accept(val);
    }

    private void trimAll(ExtractDTO dto) {
        if (dto.getBrcNo() != null) dto.setBrcNo(dto.getBrcNo().trim());
        if (dto.getCorpName() != null) dto.setCorpName(dto.getCorpName().trim());
        if (dto.getRepName() != null) dto.setRepName(dto.getRepName().trim());
        if (dto.getCorpNo() != null) dto.setCorpNo(dto.getCorpNo().trim());
        if (dto.getHqAddress() != null) dto.setHqAddress(dto.getHqAddress().trim());
        if (dto.getBusiType() != null) dto.setBusiType(dto.getBusiType().trim());
        if (dto.getBusiItem() != null) dto.setBusiItem(dto.getBusiItem().trim());
    }
}
