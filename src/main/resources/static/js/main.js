// /js/main.js
'use strict';

(function () {
  // 엔드포인트
  const EXTRACT_URL = '/extract/pdfText';   // PDF 추출 Controller
  const SAVE_URL    = '/brc/save';          // PDF 추출 Info 저장 Controller

  // DOM
  const pdfInput       = document.getElementById('pdfInput');
  const pdfViewer      = document.getElementById('pdfViewer');
  const pdfPlaceholder = document.getElementById('pdfPlaceholder');
  const fileName       = document.getElementById('fileName');
  const btnReset       = document.getElementById('btnReset');
  const btnExtract     = document.getElementById('btnExtract');
  const btnSave        = document.getElementById('btnSave');
  const uploadError    = document.getElementById('uploadError');
  const uploadOk       = document.getElementById('uploadOk');
  const brcForm        = document.getElementById('brcForm');
  const pageContainer  = document.getElementById('pageContainer');

  const brcNoEl     = document.getElementById('brcNo');
  const corpNameEl  = document.getElementById('corpName');
  const repNameEl   = document.getElementById('repName');
  const corpNoEl    = document.getElementById('corpNo');
  const hqAddressEl = document.getElementById('hqAddress');
  const busiTypeEl  = document.getElementById('busiType');
  const busiItemEl  = document.getElementById('busiItem');

  //  오버레이 타겟
  const rightCard = document.getElementById('rightCard');
  const cardDim   = document.getElementById('cardDim');
  const dimText   = document.getElementById('dimText');

  function show(el, yes) { if (el) el.style.display = yes ? '' : 'none'; }
  function resetMessages() { show(uploadError, false); show(uploadOk, false); }

  //  섹션 바쁨 상태 토글
  function setBusy(isBusy, text) {
    if (!rightCard || !cardDim || !dimText) return;
    rightCard.classList.toggle('busy', !!isBusy);
    rightCard.setAttribute('aria-busy', isBusy ? 'true' : 'false');

    if (isBusy) {
      dimText.textContent = text || '처리중입니다…';
      cardDim.classList.add('show');
      cardDim.setAttribute('aria-hidden', 'false');
      if (btnExtract) btnExtract.disabled = true;
      if (btnSave)    btnSave.disabled = true;
    } else {
      cardDim.classList.remove('show');
      cardDim.setAttribute('aria-hidden', 'true');
      if (btnExtract) btnExtract.disabled = !(pdfInput && pdfInput.files && pdfInput.files.length > 0);
      if (btnSave)    btnSave.disabled = false;
    }
  }

  // 파일 선택
  pdfInput?.addEventListener('change', () => {
    resetMessages();
    if (pdfInput.files && pdfInput.files.length > 0) {
      const file = pdfInput.files[0];
      fileName.textContent = file.name;
      if (btnExtract) btnExtract.disabled = false;

      const url = URL.createObjectURL(file);
      pdfViewer.src = url;
      pdfViewer.style.display = '';
      pdfPlaceholder.style.display = 'none';
      show(uploadOk, true);
    } else {
      fileName.textContent = '선택된 파일 없음';
      if (btnExtract) btnExtract.disabled = true;

      pdfViewer.src = '';
      pdfViewer.style.display = 'none';
      pdfPlaceholder.style.display = '';
      show(uploadError, true);
    }
  });

  // 초기화
  btnReset?.addEventListener('click', () => {
    if (!confirm('초기화 하시겠습니까?')) return;

    resetMessages();
    if (pdfInput) pdfInput.value = '';
    fileName.textContent = '선택된 파일 없음';
    if (btnExtract) btnExtract.disabled = true;

    try { if (pdfViewer.src && pdfViewer.src.startsWith('blob:')) URL.revokeObjectURL(pdfViewer.src); } catch (e) {}

    pdfViewer.src = '';
    pdfViewer.style.display = 'none';
    pdfPlaceholder.style.display = '';
    brcForm.reset();
  });

  // 추출
  btnExtract?.addEventListener('click', async () => {
    resetMessages();
    if (!pdfInput.files || pdfInput.files.length === 0) {
      show(uploadError, true);
      alert('PDF 파일을 먼저 선택해 주세요.');
      return;
    }
    const fd = new FormData();
    fd.append('pdfFile', pdfInput.files[0]);

    setBusy(true, '추출중입니다.');
    try {
      const res = await fetch(EXTRACT_URL, { method: 'POST', body: fd });
      if (!res.ok) throw new Error(`추출 실패 (${res.status})`);
      const data = await res.json().catch(() => ({}));

      if (data.brcNo)     brcNoEl.value = data.brcNo;
      if (data.corpName)  corpNameEl.value = data.corpName;
      if (data.repName)   repNameEl.value = data.repName;
      if (data.corpNo)    corpNoEl.value = data.corpNo;
      if (data.hqAddress) hqAddressEl.value = data.hqAddress;
      if (data.busiType)  busiTypeEl.value = data.busiType;
      if (data.busiItem)  busiItemEl.value = data.busiItem;

      if (data.pdfUrl) {
        pdfViewer.src = data.pdfUrl;
        pdfViewer.style.display = '';
        pdfPlaceholder.style.display = 'none';
      }
      //  완료 alert 제거
    } catch (e) {
      console.error(e);
      alert('추출 중 오류가 발생했습니다.');
    } finally {
      setBusy(false);
    }
  });

  // 저장
  btnSave?.addEventListener('click', async () => {
    resetMessages();
    if (!pdfInput.files || pdfInput.files.length === 0) {
      show(uploadError, true);
      alert('PDF 파일을 먼저 선택해 주세요.');
      return;
    }

    const fd = new FormData();
    fd.append('pdfFile', pdfInput.files[0]);
    fd.append('brcNo',     brcNoEl.value || '');
    fd.append('corpName',  corpNameEl.value || '');
    fd.append('repName',   repNameEl.value || '');
    fd.append('corpNo',    corpNoEl.value || '');
    fd.append('hqAddress', hqAddressEl.value || '');
    fd.append('busiType',  busiTypeEl.value || '');
    fd.append('busiItem',  busiItemEl.value || '');

    setBusy(true, '저장중입니다.');
    try {
      const res = await fetch(SAVE_URL, { method: 'POST', body: fd });
      console.log('[SAVE] status:', res.status, res.statusText);

      // 실패면 서버 메시지 최대한 보여주기
      if (!res.ok) {
        let serverMsg = '';
        try {
          // 서버가 JSON이면 이쪽, 아니면 text
          serverMsg = await res.text();
        } catch (e) {
        // 필요시 작성
        }
        throw new Error(serverMsg || `저장 실패 (${res.status})`);
      }
    } catch (e) {
      console.error('[SAVE] error:', e);
      alert('저장 중 오류가 발생했습니다.\n' + (e?.message || ''));
    } finally {
      setBusy(false);
    }
  });
})();
