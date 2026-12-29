"""Telefon gerektirmeyen T4 sayım testleri."""
import csv
import io
import sqlite3
import tempfile
import unittest
from contextlib import closing, redirect_stdout
from pathlib import Path
from unittest.mock import patch

import t4_say as t4


class SayimTesti(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.dizin = Path(tmp.name)
        self.db = self.dizin / "sunucu.db"
        self.hedef = dict(ihtiyac=18, yol_kapanmasi=1, teslimat=1)
        self.olaylar = []
        with closing(sqlite3.connect(self.db)) as db:
            # Tekrarlı satırları da sınamak için test tablosunda benzersizlik kısıtı yok.
            db.executescript("""
                CREATE TABLE saha_kayitlari (tur TEXT, cihaz_kayit_id TEXT);
                CREATE TABLE teslimatlar (cihaz_kayit_id TEXT);
                INSERT INTO saha_kayitlari VALUES ('ihtiyac', 'eski');
            """)
            for tur, adet in self.hedef.items():
                for i in range(adet):
                    k = f"{tur}-{i}"
                    self.olaylar.append(f"I/YardimRotaT3: {tur}_kaydedildi t=100 id={k}")
                    db.execute("INSERT INTO saha_kayitlari VALUES (?,?)", (tur, k))
                    if tur == "teslimat":
                        db.execute("INSERT INTO teslimatlar VALUES (?)", (k,))
            db.commit()

    def degistir(self, sql):
        with closing(sqlite3.connect(self.db)) as db:
            db.executescript(sql)

    def satir(self, tur):
        rows, _ = t4.say(self.olaylar, self.db, self.hedef)
        return next(r for r in rows if r["tur"] == tur)

    def test_iki_gunluk_ve_csv(self):
        saha, sofor, csv_yolu = [self.dizin / ad for ad in ("saha.log", "sofor.log", "sonuc.csv")]
        saha.write_text("\n".join(self.olaylar[:-1]), encoding="utf-8")
        sofor.write_text(self.olaylar[-1], encoding="utf-8")
        args = ["t4_say", "--gunluk", str(saha), "--gunluk", str(sofor), "--db", str(self.db),
                "--yol", "1", "--teslimat", "1", "--csv", str(csv_yolu)]
        with patch("sys.argv", args), redirect_stdout(io.StringIO()) as cikti:
            self.assertEqual(t4.main(), 0)
        self.assertIn("| toplam | 20 | 20 | 20 | 20 |", cikti.getvalue())
        with csv_yolu.open(encoding="utf-8-sig", newline="") as f:
            rows = list(csv.DictReader(f))
        self.assertEqual([r["tur"] for r in rows], [*self.hedef, "toplam"])
        self.assertEqual(rows[-1]["sonuc"], "Geçti")
        self.assertNotIn("teslimat-0", csv_yolu.read_text(encoding="utf-8"))

    def test_yeniden_iletim_cift_kayit_degil(self):
        self.olaylar += ["teslimat_iletildi t=200 id=teslimat-0 http=201",
                         "teslimat_iletildi t=300 id=teslimat-0 http=200"]
        r = self.satir("teslimat")
        self.assertEqual((r["yineli_iletim"], r["sunucu_tekrar"], r["sonuc"]), (1, 0, "Geçti"))

    def test_eksik_ve_ret(self):
        self.degistir("DELETE FROM saha_kayitlari WHERE tur='yol_kapanmasi';")
        self.olaylar.append("kayit_reddedildi t=200 id=yol_kapanmasi-0 tur=YOL_KAPANMASI http=400")
        r = self.satir("yol_kapanmasi")
        self.assertEqual((r["eksik"], r["ret"], r["sonuc"]), (1, 1, "Kaldı"))

    def test_cift_satir_ve_cift_olay(self):
        self.degistir("INSERT INTO saha_kayitlari VALUES ('ihtiyac','ihtiyac-1');")
        self.olaylar.append(self.olaylar[0])
        r = self.satir("ihtiyac")
        self.assertEqual((r["cihaz_tekrar"], r["sunucu_tekrar"], r["sonuc"]), (1, 1, "Kaldı"))

    def test_teslimat_ayrica_dogrulanir(self):
        self.degistir("DELETE FROM teslimatlar;")
        r = self.satir("teslimat")
        self.assertEqual((r["teslim_hatasi"], r["sonuc"]), (1, "Kaldı"))

    def test_yanlis_tur(self):
        self.degistir("UPDATE saha_kayitlari SET tur='ihtiyac' WHERE tur='teslimat';")
        self.assertEqual(self.satir("teslimat")["sonuc"], "Kaldı")

    def test_eksik_cihaz_gunlugu(self):
        self.olaylar.pop()
        self.assertEqual(self.satir("teslimat")["sonuc"], "Kaldı")

    def test_kimliksiz_olay(self):
        with self.assertRaises(ValueError):
            t4.kayitlari_oku(["ihtiyac_kaydedildi t=100 nokta=N01"])

    def test_sadece_ihtiyac(self):
        rows, _ = t4.say(self.olaylar[:18], self.db, dict(ihtiyac=18, yol_kapanmasi=0, teslimat=0))
        self.assertEqual([r["sonuc"] for r in rows], ["Geçti"])


if __name__ == "__main__":
    unittest.main()
