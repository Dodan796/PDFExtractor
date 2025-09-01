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

@Service
public class ExtractServiceImpl implements ExtractService {

    @Value("${app.ocr.tesseract.datapath:C:/Program Files/Tesseract-OCR/tessdata}")
    private String tessDataPath;

    @Value("${app.ocr.tesseract.lang:kor+eng}")
    private String tessLang;

    private static final int OCR_DPI   = 450;   // 300~450 권장
    private static final int MAX_WIDTH = 2000;  // 과도한 이미지 축소 기준

    @Override
    public ExtractDTO extractPdf(MultipartFile pdfFile) throws Exception {
        String text;

        // PDFBox 3.x: InputStream → RandomAccessReadBuffer 로 포장해서 Loader.loadPDF
        try (InputStream in = pdfFile.getInputStream();
             RandomAccessRead rar = new RandomAccessReadBuffer(in);
             PDDocument document = Loader.loadPDF(rar)) {

            // 1) 텍스트 PDF부터 시도
            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setSortByPosition(true);
            text = stripper.getText(document);
            text = (text == null) ? "" : text.trim();

            // 2) 텍스트가 너무 적으면(스캔본 가정) Tess4J OCR 폴백
            if (text.replaceAll("\\s+", "").length() < 20) {
                PDFRenderer renderer = new PDFRenderer(document);
                ITesseract tesseract = new Tesseract();
                tesseract.setDatapath(tessDataPath); // kor.traineddata 위치
                tesseract.setLanguage(tessLang);     // kor+eng 권장

                StringBuilder ocr = new StringBuilder();
                for (int i = 0; i < document.getNumberOfPages(); i++) {
                    BufferedImage src = renderer.renderImageWithDPI(i, OCR_DPI);

                    // 그레이스케일
                    BufferedImage gray = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_BYTE_GRAY);
                    Graphics2D g = gray.createGraphics();
                    g.drawImage(src, 0, 0, null);
                    g.dispose();
                    src.flush();

                    // 과대 이미지 축소
                    if (gray.getWidth() > MAX_WIDTH) {
                        int newW = MAX_WIDTH;
                        int newH = (int) (gray.getHeight() * (newW / (double) gray.getWidth()));
                        BufferedImage scaled = new BufferedImage(newW, newH, BufferedImage.TYPE_BYTE_GRAY);
                        Graphics2D g2 = scaled.createGraphics();
                        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                        g2.drawImage(gray, 0, 0, newW, newH, null);
                        g2.dispose();
                        gray.flush();
                        gray = scaled;
                    }

                    try {
                        String page = tesseract.doOCR(gray);
                        if (page != null) ocr.append(page).append('\n');
                    } catch (TesseractException ignore) {
                        // 페이지 단위 실패는 무시하고 다음 페이지 진행
                    } finally {
                        gray.flush();
                    }
                }
                text = ocr.toString().trim();
            }
        }

        // 3) 라인 분리 후 7필드 파싱
        String[] lines = text.isEmpty() ? new String[0] : text.split("\\R");
        return parseToDto(lines);
    }

    /* ======================= 7필드 파서 ======================= */

    private ExtractDTO parseToDto(String[] ocrLines) {
        ExtractDTO dto = new ExtractDTO();
        if (ocrLines == null || ocrLines.length == 0) return dto;

        String text = normalize(String.join("\n", ocrLines));

        // 1) 등록번호 000-00-00000
        Matcher m = Pattern.compile("등록번호\\s*:\\s*([0-9]{3}-[0-9]{2}-[0-9]{5})").matcher(text);
        if (m.find()) dto.setBrcNo(m.group(1));

        // 2) 법인명(단체명)/상호
        String corpName = grabSingleLineValue(text,
                Arrays.asList("법인명\\(단체명\\)", "법인명", "상호", "상  호"),
                Arrays.asList("대표자", "등록번호", "법인등록번호", "본점 소재지", "사업장 소재지", "사업의 종류", "업태", "종목"));
        if (corpName != null) dto.setCorpName(cleanTail(corpName));

        // 3) 대표자
        m = Pattern.compile("대표자\\s*:\\s*([\\p{IsHangul}A-Za-z·\\.\\s]{1,40})").matcher(text);
        if (m.find()) dto.setRepName(cleanTail(m.group(1)));

        // 4) 법인등록번호
        m = Pattern.compile("법인등록번호\\s*:\\s*([0-9\\-]{8,20})").matcher(text);
        if (m.find()) dto.setCorpNo(cleanTail(m.group(1)));

        // 5) 본점소재지(멀티라인: 라벨 감지 시 즉시 중단)
        String address = grabMultilineValue(text,
                Arrays.asList("본점 소재지", "본점소재지", "사업장 소재지", "사업장소재지"),
                Arrays.asList("사업의 종류", "종류", "업태", "업종", "전자세금", "발급사유", "법인등록번호",
                        "사업자 단위 과세", "대표자", "등록번호", "법인명", "상호"));
        if (address != null) dto.setHqAddress(cleanTail(address));

        // 6) 업태/종목
        String typeOnly = grabSingleLineValue(text,
                Arrays.asList("업태"),
                Arrays.asList("종목", "사업의 종류", "본점 소재지", "대표자", "법인등록번호", "등록번호"));

        String itemOnly = grabSingleLineValue(text,
                Arrays.asList("종목"),
                Arrays.asList("업태", "사업의 종류", "본점 소재지", "대표자", "법인등록번호", "등록번호"));

        String merged = grabSingleLineValue(text,
                Arrays.asList("사업의 종류", "종류"),
                Arrays.asList("전자세금", "발급사유", "본점 소재지", "대표자", "법인등록번호", "등록번호", "사업장 소재지"));

        if (typeOnly != null) dto.setBusiType(cleanTail(typeOnly));
        if (itemOnly != null) dto.setBusiItem(cleanTail(itemOnly));

        if (isEmpty(dto.getBusiType()) && isEmpty(dto.getBusiItem()) && merged != null) {
            String[] ti = splitBusiTypeItem(merged); // '...업' 기준 분리
            dto.setBusiType(cleanTail(ti[0]));
            dto.setBusiItem(cleanTail(ti[1]));
        }

        trimAll(dto);
        return dto;
    }

    /* =================== 멀티라인(주소) 수집 보강 =================== */

    /** 라벨 이후부터 다음 라벨/키워드 전까지 여러 줄 수집
     *  - 라벨 줄을 만나면 괄호 여부와 무관하게 즉시 중단
     *  - OCR 공백/전각콜론 변형 고려
     */
    private String grabMultilineValue(String text, List<String> labels, List<String> stopKeywords) {
        for (String rawLabel : labels) {
            String labelQuoted = Pattern.quote(rawLabel);
            // 동일 줄 값 확보
            Pattern p = Pattern.compile("(" + labelQuoted + ")\\s*[:：]\\s*([^\\n]*)");
            Matcher m = p.matcher(text);
            if (!m.find()) continue;

            String firstVal = m.group(2) == null ? "" : m.group(2).trim();

            // 다음 줄부터 스캔
            int nextPos = m.end();
            if (nextPos < text.length() && text.charAt(nextPos) == '\n') nextPos++;

            StringBuilder sb = new StringBuilder(firstVal);

            String rest = nextPos >= text.length() ? "" : text.substring(nextPos);
            String[] lines = rest.split("\\n");

            int appendedLines = 0;
            for (String ln : lines) {
                String s = ln.trim();
                if (s.isEmpty()) break;

                // ★ 라벨/차단 키워드 감지 시 즉시 중단
                if (isStopLine(s, stopKeywords)) break;

                sb.append(' ').append(s);
                appendedLines++;

                // 과도한 길이 방지
                if (sb.length() > 800 || appendedLines > 6) break;
            }

            String val = sb.toString().replaceAll(" +", " ").trim();
            if (!val.isEmpty()) return val;
        }
        return null;
    }

    /** 다음 라벨/차단 키워드 여부 판단 (OCR 공백/콜론 변형까지 고려) */
    private boolean isStopLine(String line, List<String> stopKeywords) {
        if (line == null) return false;

        // 공백류/전각콜론 등을 정규화해서 비교
        String norm = line
                .replaceAll("[\\s\\u00A0\\u2000-\\u200B]+", "") // 모든 공백류 제거
                .replace('：', ':')
                .replace("::", ":")
                .replaceAll("^[:]+", "") // 앞쪽 콜론 제거
                .toLowerCase();

        // 흔한 라벨들
        String[] stopHeads = {
                "대표자:", "등록번호:", "법인등록번호:",
                "사업의종류:", "종류:", "업태:", "업종:",
                "전자세금", "발급사유", "사업자단위과세",
                "법인명:", "상호:"
        };

        for (String head : stopHeads) {
            String h = head.replaceAll("\\s+", "");
            if (norm.startsWith(h)) return true; // 줄 시작이 라벨이면 중단
        }

        // 키워드 포함(보수적으로)
        if (stopKeywords != null) {
            for (String kw : stopKeywords) {
                if (kw == null || kw.isEmpty()) continue;
                String nkw = kw.replaceAll("\\s+", "");
                if (!nkw.isEmpty() && norm.contains(nkw)) return true;
            }
        }
        return false;
    }

    /* ========================= 공통 유틸 ========================= */

    /** OCR 노이즈 표준화 */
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

        // 라인 트림
        String[] lines = t.split("\\n");
        StringBuilder sb = new StringBuilder();
        for (String ln : lines) {
            String trimmed = ln.trim();
            if (!trimmed.isEmpty()) sb.append(trimmed).append("\n");
        }
        return sb.toString().trim();
    }

    /** 라벨:값 (같은 줄) 추출 */
    private String grabSingleLineValue(String text, List<String> labels, List<String> stops) {
        for (String label : labels) {
            Pattern p = Pattern.compile("(" + label + ")\\s*:\\s*([^\\n]+)");
            Matcher m = p.matcher(text);
            if (m.find()) {
                String val = m.group(2).trim();
                for (String stop : stops) {
                    val = val.replaceAll("\\b" + stop + "\\b.*$", "").trim();
                }
                if (!val.isEmpty()) return val;
            }
        }
        return null;
    }

    /** "정보통신업 소프트웨어개발" → ["정보통신업", "소프트웨어개발"] */
    private String[] splitBusiTypeItem(String merged) {
        String s = merged == null ? "" : merged.trim().replaceAll(" +", " ");
        if (s.isEmpty()) return new String[] { null, null };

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
        if (type == null) return new String[] { null, s };

        String itemStr = item.toString().trim();
        if (itemStr.isEmpty()) itemStr = null;
        return new String[] { type, itemStr };
    }

    /** 끝 구두점 정리 */
    private String cleanTail(String v) {
        if (v == null) return null;
        String s = v.trim();
        s = s.replaceAll("[\\p{Z}\\s]+$", "");
        s = s.replaceAll("[:;|。，．、]+$", "");
        return s.trim();
    }

    private boolean isEmpty(String s) {
        return s == null || s.trim().isEmpty();
    }

    /** 최종 트림으로 데이터 청결 유지 */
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