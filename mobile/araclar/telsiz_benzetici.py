"""Telsiz benzeticisi (#96): LoRa modülü olmadan telefonlar arası telsiz yayınını taklit eder.

Her telefon (BenzetimKanali) bu sürece TCP ile bağlanır. Bir telefonun gönderdiği satır, gecikme ve kayıpla
diğer bütün telefonlara aktarılır; 200 bayttan uzun mesaj düşürülür (LoRa paket sınırı). İnternet gerekmez:
telefonlar USB ile bağlıysa `adb reverse tcp:8001 tcp:8001`, ya da bilgisayarın Wi-Fi erişim noktası.

    python mobile/araclar/telsiz_benzetici.py --port 8001 --gecikme 1-3 --kayip 0.1

Her olay ekrana zamanıyla yazılır (T3'ün internetsiz ölçümü için).
"""
import argparse
import asyncio
import random
import time

EN_BUYUK_BAYT = 200


def gunluk(*parca):
    print(f"{time.time():.3f}", *parca, flush=True)


async def main():
    p = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    p.add_argument("--port", type=int, default=8001)
    p.add_argument("--gecikme", default="1-3", help="saniye, ör. 1-3 ya da 0")
    p.add_argument("--kayip", type=float, default=0.1, help="mesajın kaybolma olasılığı, 0-1")
    p.add_argument("--tohum", type=int, help="aynı kayıp ve gecikmeler için rastgelelik tohumu")
    a = p.parse_args()
    alt, _, ust = a.gecikme.partition("-")
    alt, ust = float(alt), float(ust or alt)
    rastgele = random.Random(a.tohum)
    istemciler: dict[asyncio.StreamWriter, str] = {}

    async def aktar(gonderen, satir):
        for w, ad in list(istemciler.items()):
            if w is gonderen:
                continue
            if rastgele.random() < a.kayip:
                gunluk("KAYIP", ad, satir[:40])
                continue
            await asyncio.sleep(rastgele.uniform(alt, ust))
            try:
                w.write(satir + b"\n")
                await w.drain()
                gunluk("ULASTI", ad, satir[:40])
            except ConnectionError:
                pass

    async def baglanti(r: asyncio.StreamReader, w: asyncio.StreamWriter):
        ad = "%s:%s" % w.get_extra_info("peername")[:2]
        istemciler[w] = ad
        gunluk("BAGLANDI", ad, f"({len(istemciler)} cihaz)")
        try:
            while satir := await r.readline():
                satir = satir.rstrip(b"\r\n")
                if not satir:
                    continue
                if len(satir) > EN_BUYUK_BAYT:
                    gunluk("UZUN", ad, len(satir), "bayt, düşürüldü")
                    continue
                gunluk("YAYIN", ad, len(satir), "bayt", satir[:40])
                asyncio.create_task(aktar(w, satir))
        finally:
            istemciler.pop(w, None)
            gunluk("KOPTU", ad)

    sunucu = await asyncio.start_server(baglanti, "127.0.0.1", a.port)
    gunluk(f"Telsiz benzeticisi 127.0.0.1:{a.port}, gecikme {alt}-{ust} sn, kayıp %{a.kayip * 100:.0f}")
    async with sunucu:
        await sunucu.serve_forever()


if __name__ == "__main__":
    asyncio.run(main())
