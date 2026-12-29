"""Yapay olaylarla ölçüm testleri. Telefon ve ADB bağlantısı gerekmez."""
import csv
import io
import tempfile
import unittest
from contextlib import redirect_stdout
from pathlib import Path
from unittest.mock import patch

with patch("shutil.which", return_value="adb"):
    import t3_olc


def saha(i, zaman):
    return [("yol_kapanmasi_kaydedildi", zaman, f"id={i} konum=1,2"),
            ("yol_kapanmasi_iletildi", zaman + 100, f"id={i} http=201")]


def rota(t, arac="A1", surum=2):
    return ("yeni_rota_ekranda", t, f"plan=p-001 surum={surum} arac={arac}")


class OlcumTesti(unittest.TestCase):
    def test_arac_telsiz_ve_zaman_penceresi(self):
        olaylar = [rota(999, surum=1), rota(1500, "A2"),
                   ("yeni_rota_ekranda", 1700, "plan=p-001 kaynak=telsiz arac=A1"),
                   rota(4000, surum=3), rota(3000, surum=2)]
        sonuc = t3_olc.eslestir(saha(1, 1000) + saha(2, 4000), olaylar, "A1")
        self.assertEqual([s[2][1] for s in sonuc], [3000, 4000])

    def test_ayni_surum_ve_gec_iletim_sayilmaz(self):
        gec = [("yol_kapanmasi_kaydedildi", 0, "id=1"), ("yol_kapanmasi_iletildi", 5500, "id=1")]
        sonuc = t3_olc.eslestir(gec + saha(2, 5000), [rota(2000), rota(6500)], "A1")
        self.assertIsNone(sonuc[0][1])
        self.assertIsNone(sonuc[1][2])

    def test_eksik_iletim_ve_eksik_rota(self):
        sonuc = t3_olc.eslestir(saha(1, 0)[:1] + saha(2, 5000), [rota(1000)])
        with redirect_stdout(io.StringIO()) as cikti:
            t3_olc.raporla(sonuc)
        self.assertIn("iletim doğrulanamadı", cikti.getvalue())
        self.assertIn("yeni rota gelmedi", cikti.getvalue())
        self.assertIn("10 ek deneme", cikti.getvalue())
        self.assertNotIn("ortalama", cikti.getvalue())

    def test_on_olcum_esik_ve_csv(self):
        olaylar, ekran = [], []
        for i, sure in enumerate([2000] * 8 + [10000, 10010]):
            olaylar.extend(saha(i, i * 15000))
            ekran.append(rota(i * 15000 + sure, surum=i + 2))
        sonuc = t3_olc.eslestir(olaylar, ekran, "A1")
        with tempfile.TemporaryDirectory() as klasor, redirect_stdout(io.StringIO()) as cikti:
            yol = Path(klasor) / "sonuc.csv"
            t3_olc.raporla(sonuc, yol)
            self.assertIn("ortalama 3.601", cikti.getvalue())
            self.assertIn("en kötü 10.010", cikti.getvalue())
            self.assertNotIn("ek deneme", cikti.getvalue())
            with yol.open(encoding="utf-8", newline="") as f:
                satirlar = list(csv.DictReader(f))
            self.assertEqual(len(satirlar), 10)
            self.assertEqual([r["durum"] for r in satirlar[-2:]], ["geçti", "KALDI"])
            with self.assertRaises(FileExistsError):
                t3_olc.raporla(sonuc, yol)


if __name__ == "__main__":
    unittest.main()
