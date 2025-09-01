<%@ page language="java" contentType="text/html; charset=UTF-8"
    pageEncoding="UTF-8"%>
<%@taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>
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
  <div class="sub">PDF 파일을 업로드하고, 기본 정보를 입력/확인하세요.</div>

  <div class="container">
    <!-- 왼쪽: PDF 미리보기 -->
    <section class="card">
      <div class="card-header">
        <div class="card-title">PDF 미리보기</div>
      </div>
      <div class="card-body">
        <div class="pdf-wrap" id="pdfWrap">
          <!-- 서버에서 pdfUrl을 넘겨준 경우 표시 -->
          <%
            String pdfUrl = (String) request.getAttribute("pdfUrl");
            boolean hasServerPdf = pdfUrl != null && !pdfUrl.isEmpty();
          %>
          <iframe id="pdfViewer" title="PDF Preview" style="<%= hasServerPdf ? "" : "display:none;" %>"
                  src="<%= hasServerPdf ? pdfUrl : "" %>"></iframe>
          <div id="pdfPlaceholder" class="placeholder" style="<%= hasServerPdf ? "display:none;" : "" %>">
            PDF 파일을 선택하면 이 영역에 미리보기가 표시됩니다.
          </div>
        </div>
        <div class="hint">브라우저의 PDF 뷰어가 비활성화되어 있으면 다운로드만 동작할 수 있습니다.</div>
      </div>
    </section>

    <!-- 오른쪽: 업로드 + 정보 입력 -->
    <section class="card">
      <div class="card-header">
        <div class="card-title">파일 업로드 & 정보 입력</div>
        <div class="actions">
          <!-- 필요 시 CSRF 토큰을 여기에 추가
          <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}">
          -->
          <button class="btn reset" type="button" id="btnReset">초기화</button>
          <button class="btn primary" type="submit" form="brcForm">저장</button>
        </div>
      </div>

      <div class="card-body">
        <!-- 업로드 바 -->
        <form id="brcForm" action="/brc/upload.do" method="post" enctype="multipart/form-data">
          <div class="uploader">
            <label class="file-btn" for="pdfInput">PDF 선택</label>
            <input id="pdfInput" name="pdfFile" type="file" accept="application/pdf" style="display:none" />
            <span class="file-name" id="fileName">선택된 파일 없음</span>

            <div class="actions">
              <button type="button" class="btn secondary" id="btnDownload" disabled>PDF 추출</button>
            </div>
          </div>
          <div id="uploadError" class="error">파일을 선택해 주세요.</div>
          <div id="uploadOk" class="success">파일이 준비되었습니다.</div>

          <!-- 정보 입력 박스 -->
          <div class="grid" style="margin-top:14px;">
            <div class="field">
              <label for="brcNo">등록번호</label>
              <input type="text" id="brcNo" name="brcNo" placeholder="예: 486-86-02579" autocomplete="off" />
            </div>
            <div class="field">
              <label for="corpName">법인명</label>
              <input type="text" id="corpName" name="corpName" placeholder="예: 주식회사 오디소프트" autocomplete="off" />
            </div>

            <div class="field">
              <label for="repName">대표자</label>
              <input type="text" id="repName" name="repName" placeholder="예: 박동철" autocomplete="off" />
            </div>
            <div class="field">
              <label for="corpNo">법인등록번호</label>
              <input type="text" id="corpNo" name="corpNo" placeholder="예: 160111-0625488" autocomplete="off" />
            </div>

            <div class="field full">
              <label for="hqAddress">본점소재지</label>
              <textarea id="hqAddress" name="hqAddress" placeholder="예: 대전 서구 둔산대로117번길 44, 303호(만년동, 엑스포오피스텔)"></textarea>
            </div>

            <div class="field">
              <label for="businessType">업태</label>
              <input type="text" id="busiType" name="busiType" placeholder="예: 정보통신업" autocomplete="off" />
            </div>
            <div class="field">
              <label for="businessItem">종목</label>
              <input type="text" id="busiItem" name="busiItem" placeholder="예: 소프트웨어개발" autocomplete="off" />
            </div>
          </div>
        </form>

        <div class="hint" style="margin-top:10px;">
          서버 엔드포인트는 <code>/brc/upload.do</code>로 가정했습니다. 필요 시 Controller 매핑에 맞게 변경하세요.
        </div>
      </div>
    </section>
  </div>
</body>
</html>