<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>
<!DOCTYPE html>
<html>
<head>
  <meta charset="UTF-8">
  <title>pdfExtractor</title>
  <link rel="stylesheet" type="text/css" href="<c:url value='/css/main.css'/>">
  <script src="<c:url value='/js/main.js'/>" defer></script>
</head>
<body>
  <h1>사업자등록증 업로드</h1>

  <div id="pageContainer" class="container">
    <!-- 왼쪽: PDF 미리보기 -->
    <section class="card">
      <div class="card-header"><div class="card-title">PDF 미리보기</div></div>
      <div class="card-body">
        <div class="pdf-wrap" id="pdfWrap">
          <iframe id="pdfViewer" title="PDF Preview" style="display:none;"></iframe>
          <div id="pdfPlaceholder" class="placeholder">PDF 파일을 선택하면 이 영역에 미리보기가 표시됩니다.</div>
        </div>
      </div>
    </section>

    <!-- 오른쪽: 파일 선택(공용) + 독립 버튼 + 저장 폼 -->
    <section class="card" id="rightCard" aria-busy="false">
      <div class="card-header">
        <div class="card-title">파일 선택 & 정보 입력</div>
        <div class="actions">
          <button class="btn reset"   type="button" id="btnReset">초기화</button>
          <button class="btn primary" type="button" id="btnSave">저장</button>
        </div>
      </div>

      <div class="card-body">
        <!-- 파일 입력: 폼 밖 -->
        <div class="uploader">
          <label class="file-btn" for="pdfInput">PDF 선택</label>
          <input id="pdfInput" name="pdfFile" type="file" accept="application/pdf" style="display:none" />
          <span class="file-name" id="fileName">선택된 파일 없음</span>
          <div class="actions">
            <button type="button" class="btn secondary" id="btnExtract" disabled>PDF 추출</button>
          </div>
        </div>
        <div id="uploadError" class="error" style="display:none;">파일을 선택해 주세요.</div>
        <div id="uploadOk" class="success" style="display:none;">파일이 준비되었습니다.</div>

        <!-- 저장 폼: 텍스트 필드만 -->
        <form id="brcForm" onsubmit="return false;">
          <div class="grid" style="margin-top:14px;">
            <div class="field"><label for="brcNo">사업자등록번호</label><input type="text" id="brcNo" name="brcNo"></div>
            <div class="field"><label for="corpName">법인명</label><input type="text" id="corpName" name="corpName"></div>
            <div class="field"><label for="repName">대표자</label><input type="text" id="repName" name="repName"></div>
            <div class="field"><label for="corpNo">법인등록번호</label><input type="text" id="corpNo" name="corpNo"></div>
            <div class="field full"><label for="hqAddress">본점소재지</label><textarea id="hqAddress" name="hqAddress"></textarea></div>
            <div class="field"><label for="busiType">업태</label><input type="text" id="busiType" name="busiType"></div>
            <div class="field"><label for="busiItem">종목</label><input type="text" id="busiItem" name="busiItem"></div>
          </div>
        </form>
      </div>

      <!--  섹션 전체를 덮는 옅은 회색 반투명 + 블러 오버레이 -->
      <div id="cardDim" class="card-dim" aria-live="polite" aria-hidden="true">
        <div class="dim-center">
          <div class="spinner" aria-hidden="true"></div>
          <div id="dimText" class="dim-text">처리중입니다…</div>
        </div>
      </div>
    </section>
  </div>
</body>
</html>