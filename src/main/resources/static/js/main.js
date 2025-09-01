// main.js
'use strict';

function initPdfExtractor() {
  // 서버 경로 (외장 톰캣 컨텍스트 대응을 위해 JSP에서 주입 가능)
  const EXTRACT_URL = window.EXTRACT_URL || '/extract/pdfText';

  // DOM refs
  const pdfInput       = document.getElementById('pdfInput');
  const pdfViewer      = document.getElementById('pdfViewer');
  const pdfPlaceholder = document.getElementById('pdfPlaceholder');
  const fileName       = document.getElementById('fileName');
  const btnReset       = document.getElementById('btnReset');
  const btnExtract     = document.getElementById('btnDownload'); // 'PDF 추출' 버튼
  const uploadError    = document.getElementById('uploadError');
  const uploadOk       = document.getElementById('uploadOk');
  const form           = document.getElementById('brcForm');

  // Form fields (id는 화면, name은 서버 수신 키)
  const brcNoEl        = document.getElementById('brcNo');        // name="brcNo"
  const corpNameEl     = document.getElementById('corpName');     // name="corpName"
  const repNameEl      = document.getElementById('repName');      // name="repName"
  const corpNoEl       = document.getElementById('corpNo');       // name="corpNo"
  const hqAddressEl    = document.getElementById('hqAddress');    // name="hqAddress"
  const busiTypeEl = document.getElementById('busiType');         // name="busiType"
  const busiItemEl = document.getElementById('busiItem');         // name="busiItem"

  if (!pdfInput || !pdfViewer || !pdfPlaceholder) return;

  let objectUrl = null;
  const MAX_SIZE = 50 * 1024 * 1024; // 50MB

  // ====== 헬퍼 ======
  function clearPreview() {
    if (objectUrl) { URL.revokeObjectURL(objectUrl); objectUrl = null; }
    pdfViewer.src = '';
    pdfViewer.style.display = 'none';
    pdfPlaceholder.style.display = 'flex';
    if (fileName) fileName.textContent = '선택된 파일 없음';
    if (btnExtract) { btnExtract.disabled = true; btnExtract.textContent = 'PDF 추출'; }
    if (uploadOk) uploadOk.style.display = 'none';
    if (uploadError) { uploadError.textContent = '파일을 선택해 주세요.'; uploadError.style.display = 'none'; }

    [brcNoEl, corpNameEl, repNameEl, corpNoEl, hqAddressEl, busiTypeEl, busiItemEl]
      .forEach(el => el && (el.value = ''));
  }

  function getFirstNonEmpty(...vals) {
    for (const v of vals) {
      if (typeof v === 'string' && v.trim().length > 0) return v.trim();
    }
    return '';
  }

  function populateFields(data) {
    // 서버에서 내려오는 키 네이밍을 폭넓게 허용 (camel/snake/alias)
    const brcNo     = getFirstNonEmpty(data.brcNo, data.brc_no);
    const corpName  = getFirstNonEmpty(data.corpName, data.corp_name);
    const repName   = getFirstNonEmpty(data.repName, data.rep_name);
    const corpNo    = getFirstNonEmpty(data.corpNo, data.corp_no);
    const hqAddress = getFirstNonEmpty(data.hqAddress, data.hq_address, data.address);

    // 업태/종목: DTO는 busiType/busiItem, 화면 name도 busiType/busiItem으로 맞춤
    const busiType  = getFirstNonEmpty(data.busiType, data.busiType, data.business_type, data.type);
    const busiItem  = getFirstNonEmpty(data.busiItem, data.busiItem, data.business_item, data.item);

    if (brcNoEl)        brcNoEl.value        = brcNo;
    if (corpNameEl)     corpNameEl.value     = corpName;
    if (repNameEl)      repNameEl.value      = repName;
    if (corpNoEl)       corpNoEl.value       = corpNo;
    if (hqAddressEl)    hqAddressEl.value    = hqAddress;
    if (busiTypeEl) busiTypeEl.value = busiType;
    if (busiItemEl) busiItemEl.value = busiItem;
  }

  async function extractFromPdf(file) {
    const fd = new FormData();
    fd.append('pdfFile', file); // 컨트롤러: @RequestParam("pdfFile") MultipartFile pdfFile

    const resp = await fetch(EXTRACT_URL, { method: 'POST', body: fd });
    if (!resp.ok) throw new Error(`추출 실패: ${resp.status}`);
    return resp.json(); // ExtractDTO JSON
  }

  // ====== 이벤트 ======
  pdfInput.addEventListener('change', function () {
    clearPreview();

    const file = pdfInput.files && pdfInput.files[0];
    if (!file) { uploadError && (uploadError.style.display = 'block'); return; }

    // 용량 체크
    if (file.size > MAX_SIZE) {
      if (uploadError) {
        uploadError.textContent = `파일이 너무 큽니다. 최대 ${(MAX_SIZE / (1024 * 1024))}MB까지 업로드 가능합니다.`;
        uploadError.style.display = 'block';
      }
      pdfInput.value = '';
      return;
    }

    if (file.type !== 'application/pdf') {
      if (uploadError) {
        uploadError.textContent = 'PDF 파일만 선택 가능합니다.';
        uploadError.style.display = 'block';
      }
      return;
    }

    if (fileName) fileName.textContent = file.name;
    objectUrl = URL.createObjectURL(file);
    pdfViewer.src = objectUrl;
    pdfViewer.style.display = 'block';
    pdfPlaceholder.style.display = 'none';
    if (btnExtract) btnExtract.disabled = false;

    if (uploadError) uploadError.style.display = 'none';
    if (uploadOk) {
      uploadOk.style.display = 'block';
      uploadOk.textContent = '파일이 준비되었습니다. [PDF 추출]을 누르면 입력칸이 자동 채워집니다.';
    }
  });

  btnReset?.addEventListener('click', function () {
    form?.reset();
    clearPreview();
  });

  // **추출만** 수행 (저장은 하지 않음)
  btnExtract?.addEventListener('click', async function () {
    const file = pdfInput.files && pdfInput.files[0];
    if (!file) {
      if (uploadError) {
        uploadError.textContent = '먼저 PDF 파일을 선택하세요.';
        uploadError.style.display = 'block';
      }
      return;
    }

    btnExtract.disabled = true;
    const prevText = btnExtract.textContent;
    btnExtract.textContent = '추출 중...';

    try {
      const data = await extractFromPdf(file);
      console.log('[extract] data:', data); // 디버깅용

      // 입력칸 채움
      populateFields(data);

      if (uploadOk) {
        uploadOk.style.display = 'block';
        uploadOk.textContent = '추출 완료. 값을 확인/수정 후 [저장]을 눌러주세요.';
      }
      if (uploadError) uploadError.style.display = 'none';

    } catch (err) {
      console.error(err);
      if (uploadError) {
        uploadError.textContent = err?.message || '추출 중 오류가 발생했습니다.';
        uploadError.style.display = 'block';
      }
    } finally {
      btnExtract.disabled = false;
      btnExtract.textContent = prevText;
    }
  });

  // 페이지 이탈 시 blob URL 해제
  window.addEventListener('beforeunload', function () {
    if (objectUrl) URL.revokeObjectURL(objectUrl);
  });
}

document.addEventListener('DOMContentLoaded', initPdfExtractor);
