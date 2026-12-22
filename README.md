# WoolWars (Spigot 1.21.11, Java 21)

## GitHub'da derleme
1. Yeni bir depo ac. Zip'in ICINDEKILERI depo kokune yukle (pom.xml en ustte olmali).
2. .github klasoru yuklenmediyse: Add file > Create new file > .github/workflows/build.yml
3. Actions > build > yesil tik > Artifacts > WoolWars (zip icinde WoolWars.jar)

## Kurulum
1. WoolWars.jar -> plugins/  (baska eklenti gerekmez)
2. Sunucuyu baslat, konsolda uc haritanin "hazir" yazisini bekle.
3. Oyuna gir: otomatik olarak lobiye (ww_lobby) gelirsin. NPC'ye sag tikla.
Lobi, bekleme odasi ve NPC otomatik kurulur. En az 2 oyuncu gerekir.
Girisde lobiye isinlanmayi kapatmak: config.yml -> lobby.teleport-on-join: false

## Oyun
Beklerken pusula = kit, bariyer = ayril. Mac sirasinda nether yildizi = ozel uretim.

## Komutlar
Oyuncu: /ww join | leave | lobby | kit | craft | stats [oyuncu] | top
Yonetici: /ww reload | setlobby | setwaitinglobby
/ww npc create | remove | setname <ad> | sethologram a|b|c | info | tp
/ww map (veya arena) <islem> <isim>:
list, info, create, import, schem, delete, generate, regenerate, enable, disable, tp,
setlobby, setspawn, removespawn, setcenter, setborder [yaricap], setfloor,
setfloorheight <y>, setspectator, addchest, removechest, setmaxplayers <n>, forcestart, stop

## Kendi haritani ekleme
1. Dunya klasorunu sunucu klasorune koy (ana dunya olamaz; normal/overworld turunde).
2. /ww map import benimharita <dunyaKlasoru>
3. /ww map tp benimharita
4. Ortada /ww map setcenter, kenara gidip /ww map setborder
5. En az 2 noktada /ww map setspawn
6. Zemin baslangicinda /ww map setfloor, gerekirse setfloorheight
7. Her sandiga bakip /ww map addchest
8. /ww map setspectator, sonra /ww map enable benimharita
Schematic: dosyayi plugins/WoolWars/schematics/ icine koy (WorldEdit gerekir),
/ww map schem yeniisim dosya.schem

Mac, dunyanin KOPYASINDA (ww_game_...) oynanir ve sonunda silinir; haritan degismez.
Mac baslarken sablon dunya kaydedilip kapatilir; icindeki yonetici lobiye gonderilir.

## Ayarlar
config, messages, kits, items, recipes, loot, scoreboard, npc, rewards (.yml)
arenas.yml ve maps.yml eklenti tarafindan yazilir.

## Test durumu
Yapildi: harita spawn/sandik erisilebilirlik testi; Java kodunun Paper API kaynaklarina karsi
tip kontrolu; ayar dosyalarinin tutarlilik kontrolu.
YAPILMADI: Spigot'a karsi Maven derlemesi, gercek sunucuda hicbir oyun testi,
WorldEdit ve MySQL denemesi.

## Sunucuda kontrol listesi
[ ] 3 harita uretiliyor  [ ] NPC tiklaninca kuyruga giriliyor  [ ] 2 kisiyle mac basliyor
[ ] sandiklar dolu  [ ] uretim calisiyor  [ ] zemin yukseliyor  [ ] kazanan belirleniyor
[ ] envanter geri geliyor  [ ] ikinci mac ayni haritada temiz basliyor  [ ] kendi haritan
