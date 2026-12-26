// Generuje wzorce do testow (core/src/test/resources/wzorce.tsv) z kodu SupLans, zeby Suplus rozumial SUPLA dokladnie tak samo.
// Uzycie: narzedzia/wzorce.sh <katalog z repozytorium SupLans>
#include <cmath>
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <string>
#include <vector>
#include "announce.h"
#include "channels.h"
#include "supla_proto.h"
extern "C" {
#include "supla_common/srpc.h"
}

typedef std::vector<uint8_t> Bytes;
extern "C" void supla_log(int, const char *, ...) {}

static std::string hex(const void *p, size_t n) {
  std::string s; char b[3];
  for (size_t i = 0; i < n; i++) { snprintf(b, 3, "%02x", ((const uint8_t *)p)[i]); s += b; }
  return s;
}

struct Pipe { Bytes in, out; size_t pos = 0; };
static int rd(void *b, int n, void *c) {
  Pipe *p = (Pipe *)c;
  int left = (int)(p->in.size() - p->pos);
  if (left <= 0) return -1;
  if (n > left) n = left;
  memcpy(b, &p->in[p->pos], n); p->pos += n;
  return n;
}
static int wr(const void *b, int n, void *c) { Pipe *p = (Pipe *)c; p->out.insert(p->out.end(), (uint8_t *)b, (uint8_t *)b + n); return n; }
static _supla_int_t srd(void *, _supla_int_t, void *) { return -1; }
static _supla_int_t swr(void *b, _supla_int_t n, void *c) { return wr(b, n, c); }

static Pipe cli, srvOut;
static void emit(const char *name) { printf("KLIENT\t%s\t%s\n", name, hex(cli.out.data(), cli.out.size()).c_str()); cli.out.clear(); }

int main() {
  srand(7);
  SuplaProto pr;
  uint8_t guid[16], key[16];
  for (int i = 0; i < 16; i++) { guid[i] = i * 7 + 1; key[i] = 255 - i * 3; }
  SuplaProtoIO io = {rd, wr, &cli};
  pr.begin(io, "jan@example.com", "tajne", guid, key, "Panel łazienka", "svr5.supla.org");
  pr.iterate();
  emit("rejestracja");

  TsrpcParams sp; srpc_params_init(&sp);
  sp.data_read = srd; sp.data_write = swr; sp.user_params = &srvOut;
  void *srv = srpc_init(&sp);
  srpc_set_proto_version(srv, 29);
  auto flush = [&](const char *name) {
    for (int i = 0; i < 5; i++) srpc_iterate_device(srv);
    printf("SERWER\t%s\t%s\n", name, hex(srvOut.out.data(), srvOut.out.size()).c_str());
    cli.in.insert(cli.in.end(), srvOut.out.begin(), srvOut.out.end());
    srvOut.out.clear();
    for (int i = 0; i < 5; i++) pr.iterate();
    printf("STAN\t%d\t%d\t%d\n", (int)pr.state(), pr.resultCode(), pr.activityTimeout());
    for (int i = 0; i < pr.channelCount(); i++) {
      const SuplaChannel *c = pr.channelAt(i);
      printf("KANAL\t%d\t%d\t%d\t%d\t%s\t%d\t%d\t%d\t%d\t%s\n", c->id, c->func, c->online, c->hasSensor, hex(c->value, 8).c_str(), c->sub0, c->sub1, c->thermoId, c->parentId, c->caption);
    }
    emit("odpowiedz");
  };
  TSC_SuplaRegisterClientResult_D r; memset(&r, 0, sizeof r);
  r.result_code = SUPLA_RESULTCODE_TRUE; r.ClientID = 77; r.ChannelCount = 9; r.activity_timeout = 45; r.version = 29; r.version_min = 1;
  srpc_sc_async_registerclient_result_d(srv, &r);
  flush("rejestracja");

  static TSC_SuplaChannelPack_E pe; memset(&pe, 0, sizeof pe);
  int funcs[] = {20, 60, 420, 40, 110, 180, 140, 10, 230};
  const char *names[] = {"Brama wjazdowa", "Czujnik bramy", "Salon", "Termometr salon", "Roleta", "", "Światło ogród", "Furtka", "Okno – kuchnia"};
  pe.count = 9;
  for (int i = 0; i < 9; i++) {
    auto &c = pe.items[i];
    c.Id = 100 + i; c.DeviceID = 5; c.LocationID = 6; c.Type = 7; c.Func = funcs[i]; c.Flags = 0x1122334455667788ull; c.DefaultConfigCRC32 = 99;
    c.ProtocolVersion = 21; c.online = i == 5 ? 0 : i == 4 ? 3 : 1;
    for (int k = 0; k < 8; k++) { c.value.value[k] = i * 9 + k; c.value.sub_value[k] = i + k; }
    c.value.sub_value_type = i == 0 || i == 7 ? 1 : 0;
    strcpy(c.Caption, names[i]); c.CaptionSize = strlen(names[i]) + 1;
  }
  srpc_sc_async_channelpack_update_e(srv, &pe);
  flush("paczka E");

  static TSC_SuplaChannelPack_D pd; memset(&pd, 0, sizeof pd);
  pd.count = 2;
  for (int i = 0; i < 2; i++) {
    auto &c = pd.items[i];
    c.Id = 200 + i; c.Func = 140; c.Flags = 0xAABBCCDD; c.online = 1; c.value.value[0] = 1;
    strcpy(c.Caption, "D"); c.CaptionSize = 2;
  }
  srpc_sc_async_channelpack_update_d(srv, &pd);
  flush("paczka D");

  static TSC_SuplaChannelRelationPack rp; memset(&rp, 0, sizeof rp);
  rp.count = 4;
  int rel[][4] = {{2, 101, 100, 1}, {0, 103, 102, 4}, {0, 999, 100, 2}, {1, 100, 101, 1}};
  for (int i = 0; i < 4; i++) { rp.items[i].EOL = rel[i][0]; rp.items[i].Id = rel[i][1]; rp.items[i].ParentId = rel[i][2]; rp.items[i].Type = rel[i][3]; }
  srpc_sc_async_channel_relation_pack_update(srv, &rp);
  flush("powiazania");
  rp.count = 1; rp.items[0].EOL = 3; rp.items[0].Id = 103; rp.items[0].ParentId = 102; rp.items[0].Type = 4;
  srpc_sc_async_channel_relation_pack_update(srv, &rp);
  flush("powiazania od nowa");

  static TSC_SuplaChannelValuePack_B vb; memset(&vb, 0, sizeof vb);
  vb.count = 2;
  vb.items[0].Id = 100; vb.items[0].online = 1; vb.items[0].value.sub_value[0] = 1; vb.items[0].value.sub_value_type = 1;
  vb.items[1].Id = 104; vb.items[1].online = 1; vb.items[1].value.value[0] = 55;
  srpc_sc_async_channelvalue_pack_update_b(srv, &vb);
  flush("stany B");
  static TSC_SuplaChannelValuePack va; memset(&va, 0, sizeof va);
  va.count = 1; va.items[0].Id = 106; va.items[0].online = 1; va.items[0].value.value[0] = 1; va.items[0].value.sub_value[1] = 1;
  srpc_sc_async_channelvalue_pack_update(srv, &va);
  flush("stany A");

  pr.executeAction(100, ACTION_OPEN_CLOSE); pr.iterate(); emit("impuls");
  pr.shutPartially(104, 37); pr.iterate(); emit("roleta");
  pr.setBrightness(105, 80, false, false); pr.iterate(); emit("jasnosc");
  pr.setBrightness(105, 80, true, false); pr.iterate(); emit("jasnosc rgb");
  pr.setBrightness(105, 80, false, true); pr.iterate(); emit("jasnosc cct");
  pr.setTemperature(102, true, 2150, false, 0); pr.iterate(); emit("grzanie");
  pr.setTemperature(102, false, 0, true, -50); pr.iterate(); emit("chlodzenie");
  pr.setTemperature(102, true, 2000, true, 2500); pr.iterate(); emit("zakres");

  // ---- opis stanu i akcje dla losowych kanalow ----
  int all[] = {0, 10, 20, 30, 40, 42, 45, 50, 60, 70, 80, 90, 100, 110, 115, 120, 125, 130, 140, 180, 185, 190, 200, 205, 210, 220, 230, 235, 236, 240,
               250, 260, 270, 280, 300, 310, 420, 422, 425, 426, 500, 510, 520, 900, 910, 920, 930, 940, 950, 960, 970, 980, 981, 982, 990, 1000, 1010,
               1020, 1030, 1040, 1050};
  ChanOp ops[] = {OP_HOLD, OP_A, OP_B, OP_STOP, OP_SET, OP_TEMP, OP_MANUAL, OP_PROGRAM};
  auto rnd = [](int n) { return rand() % n; };
  for (int f : all)
    for (int k = 0; k < 24; k++) {
      SuplaChannel c; memset(&c, 0, sizeof c);
      c.id = 1; c.func = f; c.online = rnd(8) != 0; c.hasSensor = rnd(4) != 0; c.sub0 = rnd(2); c.sub1 = rnd(2);
      bool inv = rnd(3) == 0;
      if (f == 40 || (f >= 210 && f <= 280 && f != 230 && f != 235 && f != 236 && f != 240)) {
        double d = k == 0 ? -275 : k == 1 ? -1 : k == 2 ? NAN : (rnd(200000) - 20000) / 317.0 * (rnd(3) ? 1 : 40);
        memcpy(c.value, &d, 8);
      } else if (f == 42 || f == 45) {
        int32_t t = k == 0 ? -275000 : rnd(60000) - 20000, h = k == 1 ? -1 : k == 2 ? 100001 : rnd(100000);
        if (t % 50 == 0) t++;          // bez wartosci dokladnie w polowie: C i Java zaokraglaja je inaczej
        if (h % 500 == 0) h++;
        memcpy(c.value, &t, 4); memcpy(c.value + 4, &h, 4);
      } else if (chanKind(f) == CK_HVAC) {
        c.value[0] = rnd(2); c.value[1] = rnd(9);
        int16_t h = rnd(4000) - 500, l = rnd(4000) - 500; uint16_t fl = rnd(2048);
        memcpy(c.value + 2, &h, 2); memcpy(c.value + 4, &l, 2); memcpy(c.value + 6, &fl, 2);
      } else {
        int v[] = {0, 1, 50, 99, 100, 101, 102, 255};
        for (int i = 0; i < 8; i++) c.value[i] = rnd(3) ? v[rnd(8)] : rnd(256);
      }
      char st[64]; ChanColor col; float t = 0, h = 0;
      chanStateText(c, inv, st, sizeof st, col);
      bool ht = chanTemperature(c, t), hh = chanHumidity(c, h);
      Setpoint s = chanSetpoint(c);
      if (!s.ok) s.lo = s.hi = 0;
      printf("OPIS\t%d\t%d\t%d\t%s\t%d\t%d\t%d\t%d\t%s\t%d\t%s\t%d\t%d\t%d\t%d\t", f, c.online, c.hasSensor, hex(c.value, 8).c_str(), c.sub0, c.sub1, inv,
             (int)chanKind(f), st, (int)col, chanFuncName(f), (int)chanGateState(&c, inv), chanIsOn(c), chanLevel(c), (int)chanEvent(c, inv));
      if (ht) printf("%.3f\t", t); else printf("-\t");
      if (hh) printf("%.3f\t", h); else printf("-\t");
      printf("%d,%d,%d,%d,%d\t%d\t%d", s.ok, s.cool, s.dual, s.lo, s.hi, chanKind(f) == CK_HVAC ? (int)chanHvacMode(c) : 0, chanWarns(f));
      for (ChanOp o : ops) { const char *why; int a = chanAction(c, inv, o, why); printf("\t%d|%s", a, why); }
      printf("\n");
    }
}
