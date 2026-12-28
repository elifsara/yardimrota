// Web ve telefon hesabının eşitliği için örnekler (HerkesWebEsitlikTest bunları Kotlin'le yeniden hesaplar).
// Çalıştırma: node web/herkes/test/ornek_uret.mjs  → web/herkes/test/ornekler.json
import { readFileSync, writeFileSync } from "node:fs";
import { gunzipSync } from "node:zlib";
import { SokakAgi, YakinYerler, hedefler } from "../yakin-yerler.js";

// Noktaya en yakın düğümün bağlı olduğu sokak parçası (koridor örneği için).
SokakAgi.prototype.sokakParcasiYakin = function (e, b) {
  const [d] = this.enYakinDugum(e, b);
  return this.sokakParcasi(this.enlem[d], this.boylam[d]);
};

const kok = new URL("../../../", import.meta.url);
const ag = new SokakAgi(JSON.parse(gunzipSync(readFileSync(new URL("backend/app/planlama/veri/sokak_agi.json.gz", kok)))));
const s1 = JSON.parse(readFileSync(new URL("data/senaryolar/s1-temel.json", kok)));
const s3 = JSON.parse(readFileSync(new URL("data/senaryolar/s3-yol-kapanmasi.json", kok)));
// Yardım koridoru: noktaların yanındaki sokak parçaları (gerçekte araç rotalarının yol_cizgisi).
const koridor = s1.ihtiyac_noktalari.slice(0, 8).map((n) =>
  ag.sokakParcasiYakin(n.konum[0], n.konum[1]).map((d) => [ag.enlem[d], ag.boylam[d]]));

// Bulunulan yerler: her noktanın ve deponun 150 m kadar yanı, ayrıca haritanın dışında bir yer.
const yerler = [...s1.ihtiyac_noktalari, ...s1.depolar].map((n, i) => [
  +(n.konum[0] + 0.0012 * Math.cos(i)).toFixed(6), +(n.konum[1] + 0.0016 * Math.sin(i)).toFixed(6)]);
yerler.push([41.0, 29.0]);

const durumlar = [
  { ad: "acik", kapali: [], koridorlar: [] },
  { ad: "s3_kapali", kapali: s3.kapali_sokaklar, koridorlar: [] },
  { ad: "koridorlu", kapali: s3.kapali_sokaklar, koridorlar: koridor },
];
const hepsi = hedefler(s1);
const ornekler = durumlar.map(({ ad, kapali, koridorlar }) => {
  const h = new YakinYerler(ag, hepsi, kapali, koridorlar);
  return {
    ad, kapali, koridorlar,
    sonuclar: yerler.map((y) => ({
      yer: y,
      yerler: h.enYakinlar(y[0], y[1]).map((r) => ({ tur: r.hedef.tur, id: r.hedef.id, km: r.km, koridor_km: r.koridorKm, cizgi_uzunlugu: r.cizgi.length })),
    })),
  };
});
writeFileSync(new URL("ornekler.json", import.meta.url), JSON.stringify({ senaryo: "s1-temel.json", ornekler }) + "\n");
console.log(ornekler.map((o) => `${o.ad}: ${o.sonuclar.reduce((t, r) => t + r.yerler.length, 0)} sonuç`).join(", "));
