"""Herkese açık web sayfası (/herkes/) sunucudan açılır; sayfanın istediği uçlar yanıt verir."""
import json
from pathlib import Path

VERI = Path(__file__).resolve().parents[2] / "data" / "senaryolar"


def test_sayfa_ve_hesap_dosyasi_acilir(istemci):
    y = istemci.get("/herkes/")
    assert y.status_code == 200 and "Yakındaki yerler" in y.text
    js = istemci.get("/herkes/yakin-yerler.js")
    assert js.status_code == 200 and "javascript" in js.headers["content-type"]
    assert istemci.get("/herkes/vendor/leaflet.js").status_code == 200


def test_sayfanin_kullandigi_veriler_gelir(istemci):
    istemci.post("/senaryolar", json=json.loads((VERI / "s1-temel.json").read_text()))
    s = istemci.get("/senaryolar/s1").json()
    assert s["yol_agi"] == "sokak" and s["onemli_yerler"] and s["sehir_cikislari"]
    assert istemci.get("/sokak-agi").status_code == 200
    # Plan yokken koridor istenir, 404 gelir; sayfa bunu "koridor yok" sayar.
    assert istemci.get("/senaryolar/s1/aktif-plan").status_code == 404
