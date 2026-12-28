import gzip
import json

from app.planlama.sokak import AG_DOSYASI, ag_yukle


def test_sokak_agi_indirilir(istemci):
    y = istemci.get("/sokak-agi")
    assert y.status_code == 200
    assert y.headers["content-encoding"] == "gzip"
    ag = y.json()  # istemci gzip'i açar
    assert ag == json.loads(gzip.decompress(AG_DOSYASI.read_bytes()))
    assert len(ag["dugumler"]) == len(ag_yukle().konum)
    assert all(len(k) == 3 for k in ag["kenarlar"])
    assert "OpenStreetMap" in ag["kaynak"]


def test_degismeyen_sokak_agi_yeniden_indirilmez(istemci):
    etiket = istemci.get("/sokak-agi").headers["etag"]
    y = istemci.get("/sokak-agi", headers={"If-None-Match": etiket})
    assert (y.status_code, y.content, y.headers["etag"]) == (304, b"", etiket)
    assert istemci.get("/sokak-agi", headers={"If-None-Match": '"eski"'}).status_code == 200
