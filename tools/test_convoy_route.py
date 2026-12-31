"""Run the production route math on JDK 21 and compare the shipped assets."""
import json
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[1]
CODE = ROOT / "src/main/java/warstuff/worldgen"
RES = ROOT / "src/main/resources"
HARNESS = """
package warstuff.worldgen;
public final class RouteCheck {
    public static void main(String[] args) {
        for (int x = -30; x <= 30; x++) for (int z = -30; z <= 30; z++) {
            double d = Math.hypot(x, z);
            int s = d == 0 ? 4 : d <= 2 ? 3 : d <= 6 ? 2 : d <= 12 ? 1 : 0;
            assert ConvoyRoute.signal(x, z) == s;
            boolean ok = d >= 12 && d <= 24 && x >= Math.cos(Math.PI/6) * d;
            assert ConvoyRoute.inSector(x,z,1,0) == ok;
            assert ConvoyRoute.inSector(-x,-z,-1,0) == ok;
            assert ConvoyRoute.inSector(-z,x,0,1) == ok;
            assert ConvoyRoute.inSector(z,-x,0,-1) == ok;
        }
        assert !ConvoyRoute.inSector(12,12,1,1);
        assert !ConvoyRoute.inSector(12,0,0,0);
        assert ConvoyRoute.signal(Integer.MIN_VALUE,0)==0;
        assert !ConvoyRoute.inSector(0,Integer.MAX_VALUE,0,1);
        for (int seed : new int[]{10,11,341,350}) {
            int candidates = 0;
            for(int cx=-256;cx<=256;cx++) for(int cz=-256;cz<=256;cz++) {
                if(!SiteLayout.allowsTruck(SiteLayout.selectType(seed,cx,cz))) continue;
                int x=cx*16+7, z=cz*16+7;
                int roll=ConvoyRoute.serial(seed,x,z);
                assert roll>=0 && roll<1000;
                assert "military_base".equals(SiteLayout.selectType(seed,cx,cz)) || SiteLayout.trials(SiteLayout.selectType(seed,cx,cz))==16;
                candidates++;
                for(int step=0;step<16;step++) for(int sign:new int[]{-1,1}) {
                    int wheel=x+sign*SiteLayout.wheelOffset(step);
                    int cross=z+sign*SiteLayout.lateralOffset(step);
                    assert (wheel>>4)==cx && (cross>>4)==cz;
                    assert Math.abs(((cross+sign*8)>>4)-cz)<=1;
                    assert Math.abs(((wheel+sign*21)>>4)-cx)<=1;
                    int distance=12+ConvoyRoute.serial(seed,wheel,z)%9;
                    assert ConvoyRoute.inSector(sign*distance,0,sign,0);
                    assert Math.abs(((wheel+sign*(distance+1))>>4)-cx)<=1;
                    assert Math.abs(((wheel-sign*8)>>4)-cx)<=1;
                }
            }
            assert candidates > 0;
        }
    }
}
"""

class ConvoyTest(unittest.TestCase):
    def test_routes(self):
        with tempfile.TemporaryDirectory() as tmp:
            src = Path(tmp) / "RouteCheck.java"
            src.write_text(HARNESS, encoding="utf-8")
            subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(src),
                            str(CODE/"ConvoyRoute.java"), str(CODE/"SiteLayout.java")], check=True)
            subprocess.run(["java", "-ea", "-cp", tmp, "warstuff.worldgen.RouteCheck"], check=True)

    def test_assets(self):
        subprocess.run([sys.executable, str(ROOT/"tools/convoy.py"), "--test"], check=True)
        subprocess.run([sys.executable, str(ROOT/"tools/truck_models.py"), "--test"], check=True)
        tag = json.loads((RES/"data/warstuff/tags/item/warstuff_items.json").read_text("utf-8"))
        for name in ("convoy_log", "metal_detector", "entrenching_tool", "driver_tag"):
            self.assertEqual(tag["values"].count("warstuff:"+name), 1)
        for lang in ("en_us", "ru_ru"):
            labels = json.loads((RES/f"assets/warstuff/lang/{lang}.json").read_text("utf-8"))
            self.assertEqual(labels["convoy.warstuff.relay"].count("%s"), 2)
            for role in ("driver", "commander", "signal", "scout"):
                for suffix in ("", ".story.0", ".story.1"):
                    self.assertEqual(labels[f"convoy.warstuff.{role}{suffix}"].count("%s"), 1)
