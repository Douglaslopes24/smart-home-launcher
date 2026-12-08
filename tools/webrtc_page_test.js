// Testa a página do player WebRTC (feature/launcher/src/main/assets/webrtc_camera.html) num
// Chromium de verdade — o mesmo motor do WebView do Android. Um segundo RTCPeerConnection faz o
// papel da câmera (go2rtc): recebe a oferta, responde, troca candidatos e envia vídeo ao vivo.
// A "ponte" (Bridge) imita a do app: registra as chamadas que a página faria para o Kotlin.
//
// Uso: node tools/webrtc_page_test.js   (precisa do pacote playwright com Chromium)
const { chromium } = require('playwright');
const fs = require('fs');
const path = require('path');

const page_html = fs.readFileSync(path.join(__dirname, '../feature/launcher/src/main/assets/webrtc_camera.html'), 'utf8');

(async () => {
  const browser = await chromium.launch({ args: ['--autoplay-policy=no-user-gesture-required'] });
  const page = await browser.newPage();
  await page.route('https://camera.smart-home-launcher.invalid/', (route) => route.fulfill({ contentType: 'text/html', body: page_html }));
  // A ponte precisa existir antes do script da página rodar.
  await page.addInitScript(() => {
    window.calls = [];
    const log = (name) => (...args) => window.calls.push([name, ...args]);
    window.Bridge = { offer: log('offer'), candidate: log('candidate'), state: log('state'), playing: log('playing'), error: log('error') };
  });
  await page.goto('https://camera.smart-home-launcher.invalid/');

  const result = await page.evaluate(async () => {
    const waitFor = async (pred, ms = 10000) => {
      const end = Date.now() + ms;
      while (Date.now() < end) { const r = pred(); if (r) return r; await new Promise((r) => setTimeout(r, 50)); }
      throw new Error('tempo esgotado esperando ' + pred);
    };
    // "Câmera": vídeo de um canvas animado.
    const canvas = document.createElement('canvas'); canvas.width = 320; canvas.height = 240;
    const ctx = canvas.getContext('2d'); let t = 0;
    setInterval(() => { ctx.fillStyle = `hsl(${t++ % 360},80%,50%)`; ctx.fillRect(0, 0, 320, 240); }, 33);
    const stream = canvas.captureStream(30);
    const camera = new RTCPeerConnection();
    stream.getTracks().forEach((tr) => camera.addTrack(tr, stream));
    camera.onicecandidate = (e) => { if (e.candidate) candidate(e.candidate.toJSON()); }; // HA → página

    start(1, { iceServers: [] }, null);
    const offer = await waitFor(() => calls.find((c) => c[0] === 'offer' && c[1] === 1));
    await camera.setRemoteDescription({ type: 'offer', sdp: offer[2] });
    const answerDesc = await camera.createAnswer();
    await camera.setLocalDescription(answerDesc);
    answer(camera.localDescription.sdp);
    // Candidatos locais da página → "HA" (câmera), como o Kotlin faria.
    let sent = 0;
    const pump = setInterval(() => {
      calls.filter((c) => c[0] === 'candidate').slice(sent).forEach((c) => { sent++; camera.addIceCandidate(JSON.parse(c[2])).catch(() => {}); });
    }, 50);
    await waitFor(() => calls.find((c) => c[0] === 'playing' && c[1] === 1));
    const v = document.getElementById('v');
    const size = [v.videoWidth, v.videoHeight];
    const states = calls.filter((c) => c[0] === 'state').map((c) => c[2]);
    const candidateKeys = Object.keys(JSON.parse(calls.find((c) => c[0] === 'candidate')[2]));

    // Uma sessão nova (gen 2) descarta a anterior; nada da antiga chega com o número novo.
    stop();
    start(2, {}, null);
    await waitFor(() => calls.find((c) => c[0] === 'offer' && c[1] === 2));
    const offerHasVideo = calls.find((c) => c[0] === 'offer' && c[1] === 2)[2].includes('m=video');
    stop();
    clearInterval(pump);
    const errors = calls.filter((c) => c[0] === 'error');
    return { size, states, candidateKeys, offerHasVideo, errors, muted: v.muted };
  });
  await browser.close();

  const ok = result.size[0] === 320 && result.size[1] === 240 && result.states.includes('connected') &&
    result.candidateKeys.includes('candidate') && result.offerHasVideo && result.errors.length === 0 && result.muted === true;
  console.log(JSON.stringify(result));
  console.log(ok ? 'OK: vídeo ao vivo chegou à página pelo WebRTC' : 'FALHOU');
  process.exit(ok ? 0 : 1);
})().catch((e) => { console.error(e); process.exit(1); });
