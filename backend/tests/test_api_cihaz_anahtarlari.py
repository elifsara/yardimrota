# Örnek anahtar openssl ile üretildi (prime256v1); telefondaki CihazKimligiTest aynı anahtarla aynı kimliği bekler.
ORNEK = ("MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEaPJrYuF5acZsZqgRQksYBc3xAMZOc90G1w71k5EuTZivLugWCNqCalUmnGplDaJXP9dwwr"
         "0cqgmA1uPdwg6M4A==")
KIMLIK = "k3dfXuFQ"


def test_anahtar_kaydedilir_ve_listelenir(istemci):
    y = istemci.post("/cihaz-anahtarlari", json={"acik_anahtar": ORNEK, "rol": "saha"})
    assert (y.status_code, y.json()) == (201, {"cihaz": KIMLIK, "rol": "saha"})
    assert istemci.get("/cihaz-anahtarlari").json() == {
        "anahtarlar": [{"cihaz": KIMLIK, "rol": "saha", "acik_anahtar": ORNEK}]}


def test_ayni_anahtar_yeniden_kaydedilince_tek_kalir(istemci):
    istemci.post("/cihaz-anahtarlari", json={"acik_anahtar": ORNEK, "rol": "saha"})
    y = istemci.post("/cihaz-anahtarlari", json={"acik_anahtar": ORNEK, "rol": "sofor"})
    assert (y.status_code, y.json()["cihaz"]) == (200, KIMLIK)
    assert [a["rol"] for a in istemci.get("/cihaz-anahtarlari").json()["anahtarlar"]] == ["sofor"]


def test_gecersiz_anahtar_reddedilir(istemci):
    for anahtar in ["", "bozuk!!", "QUJD", ORNEK[:-12] + "=="]:  # boş, base64 değil, kısa, eksik
        y = istemci.post("/cihaz-anahtarlari", json={"acik_anahtar": anahtar, "rol": "saha"})
        assert (y.status_code, y.json()["hata"]) == (400, "gecersiz_anahtar"), anahtar
    rsa_gibi = "MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEA" + "A" * 40
    assert istemci.post("/cihaz-anahtarlari", json={"acik_anahtar": rsa_gibi, "rol": "saha"}).status_code == 400
    assert istemci.post("/cihaz-anahtarlari", json={"acik_anahtar": ORNEK, "rol": "hirsiz"}).status_code == 422
