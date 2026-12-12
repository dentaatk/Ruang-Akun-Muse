package com.ruangakun.app.web

/**
 * Script yang disuntikkan HANYA ke origin muse.ai. Deteksi tombol Stop dan
 * kolom ketik bersifat best-effort: struktur halaman bisa berubah.
 */
object WebScripts {
    const val BRIDGE = "RuangBridge"

    val DOCUMENT_START = """
        (function () {
          if (window.top !== window || window.__ruang) return;
          window.__ruang = true;
          function send(data) {
            try { window.RuangBridge.postMessage(JSON.stringify(data)); } catch (e) {}
          }

          // Enter = baris baru
          document.addEventListener('keydown', function (e) {
            if (e.key !== 'Enter' || e.isComposing || e.shiftKey || e.ctrlKey || e.metaKey || e.altKey) return;
            var el = e.target;
            if (!el) return;
            var area = el.tagName === 'TEXTAREA';
            if (!area && !el.isContentEditable) return;
            e.preventDefault();
            e.stopImmediatePropagation();
            if (area) document.execCommand('insertText', false, '\n');
            else document.execCommand('insertLineBreak');
          }, true);

          // Download blob: dan data:
          var MAX = 40 * 1024 * 1024;
          window.__ruangFetch = function (url, name) {
            fetch(url).then(function (r) { return r.blob(); }).then(function (blob) {
              if (blob.size > MAX) { send({ type: 'error', message: 'File lebih dari 40 MB' }); return; }
              var reader = new FileReader();
              reader.onload = function () {
                send({ type: 'file', name: name || 'download', mime: blob.type,
                       data: String(reader.result).split(',')[1] || '' });
              };
              reader.onerror = function () { send({ type: 'error', message: 'Gagal membaca file' }); };
              reader.readAsDataURL(blob);
            }).catch(function () { send({ type: 'error', message: 'Gagal mengambil file' }); });
          };
          document.addEventListener('click', function (e) {
            var a = e.target && e.target.closest ? e.target.closest('a[href]') : null;
            if (!a || !/^(blob|data):/.test(a.href)) return;
            e.preventDefault();
            e.stopImmediatePropagation();
            window.__ruangFetch(a.href, a.getAttribute('download'));
          }, true);

          // Jawaban selesai: tombol Stop pernah ada, lalu hilang 2x pengecekan
          var busy = false, gone = 0;
          setInterval(function () {
            var stop = document.querySelector(
              'button[aria-label*="stop" i], button[aria-label*="berhenti" i]');
            if (stop) {
              if (!busy) { busy = true; send({ type: 'busy' }); }
              gone = 0;
            } else if (busy && ++gone >= 2) {
              busy = false; gone = 0;
              send({ type: 'done' });
            }
          }, 1000);
        })();
    """.trimIndent()

    /**
     * Baca usage akun ini dari sesi muse.ai-nya sendiri: Server Action
     * Next.js `fetchSubscriptionAction` (POST / + header Next-Action, id
     * diambil dari bundle /_next/static, fallback id terakhir dikenal).
     * Hasil dikirim ke bridge sebagai {type:'usage', ok, ...}.
     */
    val USAGE = """
        (function () {
          function send(d) { try { window.RuangBridge.postMessage(JSON.stringify(d)); } catch (e) {} }
          if (!/(^|\.)muse\.ai${'$'}/.test(location.hostname)) { send({type:'usage', ok:false}); return; }
          var FALLBACK = '406cd44441421b58cea8309747129141947de9f499';
          function findSub(v, depth) {
            if (!v || typeof v !== 'object' || depth > 5) return null;
            if (v.subscription && typeof v.subscription === 'object') return v.subscription;
            for (var k in v) { var h = findSub(v[k], depth + 1); if (h) return h; }
            return null;
          }
          function parse(text) {
            var lines = String(text || '').split(/\r?\n/);
            for (var i = 0; i < lines.length; i++) {
              if (lines[i].indexOf('subscription') < 0) continue;
              var idx = lines[i].indexOf('{'); if (idx < 0) continue;
              try { var sub = findSub(JSON.parse(lines[i].slice(idx)), 0); if (sub) return sub; } catch (e) {}
            }
            return null;
          }
          function pctOf(label) {
            var m = String(label || '').match(/(\d{1,3}(?:[.,]\d+)?)\s*%/);
            return m ? Math.round(parseFloat(m[1].replace(',', '.'))) : -1;
          }
          function report(sub) {
            if (!sub) { send({type:'usage', ok:false}); return; }
            var usage = (sub.usage && typeof sub.usage === 'object') ? sub.usage : {};
            var percent = -1;
            if (usage.percentUsed != null && isFinite(Number(usage.percentUsed)))
              percent = Math.round(Number(usage.percentUsed));
            else percent = pctOf(sub.usageRowValueLabel);
            var reset = '';
            if (usage.resetsAt != null && isFinite(Number(usage.resetsAt))) {
              var n = Number(usage.resetsAt);
              var d = new Date(n > 1e12 ? n : n * 1000);
              if (!isNaN(d.getTime())) reset = d.toLocaleDateString('id-ID',
                {day:'numeric', month:'short', hour:'2-digit', minute:'2-digit'});
            }
            if (!reset && typeof sub.statusSubtitle === 'string')
              reset = sub.statusSubtitle.replace(/^\s*Weekly limit resets on\s+/i, '').trim();
            var plan = sub.usageRowLabel ||
              (sub.tier && typeof sub.tier === 'object' ? sub.tier.name : sub.tier) || '';
            var extraPct = pctOf(sub.topupRowValueLabel);
            if (extraPct < 0 && sub.topupTotal > 0 && sub.topupBalance != null)
              extraPct = Math.round((1 - Number(sub.topupBalance) / Number(sub.topupTotal)) * 100);
            var extra = '';
            if (sub.topupBalance != null && isFinite(Number(sub.topupBalance)))
              extra = 'sisa ' + Number(sub.topupBalance).toLocaleString('id-ID') + ' token';
            else if (typeof sub.topupRowValueLabel === 'string' && extraPct >= 0)
              extra = sub.topupRowValueLabel.replace(/\d{1,3}(?:[.,]\d+)?\s*%/, '').trim();
            if (percent < 0 && !plan) { send({type:'usage', ok:false}); return; }
            send({type:'usage', ok:true, plan:String(plan).slice(0,40),
              percent:Math.max(-1, Math.min(100, percent)), reset:String(reset).slice(0,60),
              extraPct:Math.max(-1, Math.min(100, extraPct)), extra:String(extra).slice(0,60)});
          }
          (async function () {
            try {
              var srcs = new Set();
              document.querySelectorAll('script[src*="/_next/static/"]')
                .forEach(function (s) { if (s.src) srcs.add(s.src); });
              if (performance && performance.getEntriesByType)
                performance.getEntriesByType('resource').forEach(function (r) {
                  if (r.name && r.name.indexOf('/_next/static/') >= 0 && r.name.endsWith('.js')) srcs.add(r.name);
                });
              var actionId = null;
              var re1 = /["']([0-9a-f]{40,42})["'][^;\n]{0,120}"fetchSubscriptionAction"/;
              var re2 = /"fetchSubscriptionAction"[^;\n]{0,120}["']([0-9a-f]{40,42})["']/;
              for (var src of srcs) {
                try {
                  var r = await fetch(src, {credentials:'include'});
                  if (!r.ok) continue;
                  var js = await r.text();
                  if (js.indexOf('fetchSubscriptionAction') < 0) continue;
                  var m = js.match(re1) || js.match(re2);
                  if (m) { actionId = m[1]; break; }
                } catch (e) {}
              }
              var res = await fetch('/', {
                method:'POST', credentials:'include',
                headers:{'Accept':'text/x-component',
                  'Content-Type':'text/plain;charset=UTF-8',
                  'Next-Action': actionId || FALLBACK},
                body: JSON.stringify([{includeAgreement:false}])
              });
              if (!res.ok) { send({type:'usage', ok:false}); return; }
              report(parse(await res.text()));
            } catch (e) { send({type:'usage', ok:false}); }
          })();
        })();
    """.trimIndent()
}
