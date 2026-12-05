// Chạy (cần build/classes và jar Forge/Minecraft trên classpath): javac + java RuneStatTest. Kiểm syncAttribute bằng AttributeInstance thật của Minecraft.
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.susu609.the8dungeon.rune.*;
import java.util.*;
public class RuneStatTest {
  static int fail=0;
  static void check(String name, double got, double exp){ boolean ok=Math.abs(got-exp)<1e-9; if(!ok)fail++; System.out.println((ok?"OK   ":"FAIL ")+name+": "+got+(ok?"":" (mong "+exp+")")); }
  public static void main(String[] a){
    Attribute str=new RangedAttribute("str",5,0,100), con=new RangedAttribute("con",5,0,100);
    RuneDefinition might=RuneRegistry.get("might"), vit=RuneRegistry.get("vitality"), fin=RuneRegistry.get("finesse");
    AttributeInstance s=new AttributeInstance(str,x->{}); s.setBaseValue(5);
    RuneEffects.syncAttribute(s,List.of(might)); check("STR 5 + Might",s.getValue(),7);
    for(int i=0;i<100;i++) RuneEffects.syncAttribute(s,List.of(might)); check("cập nhật 100 lần",s.getValue(),7);
    check("số modifier Rune", s.getModifiers().size(),1);
    s.setBaseValue(10); RuneEffects.syncAttribute(s,List.of(might)); check("nền 10",s.getValue(),13);
    s.setBaseValue(3); RuneEffects.syncAttribute(s,List.of(might)); check("nền 3",s.getValue(),4);
    s.setBaseValue(10); RuneEffects.syncAttribute(s,List.of()); check("xoá Might",s.getValue(),10);
    // Trait +1 (ADDITION) vẫn tính vào StatWithoutRune
    UUID trait=UUID.nameUUIDFromBytes("susu609:trait/strong".getBytes());
    s.setBaseValue(5); s.addPermanentModifier(new AttributeModifier(trait,"susu609:trait/strong",1,Operation.ADDITION));
    RuneEffects.syncAttribute(s,List.of(might)); check("STR 5 + trait 1 + Might (6 -> 6+1+1)",s.getValue(),8);
    RuneEffects.syncAttribute(s,List.of()); check("gỡ Rune không đụng trait",s.getValue(),6);
    // MULTIPLY_BASE / MULTIPLY_TOTAL
    s.removeModifier(trait); s.setBaseValue(10);
    s.addTransientModifier(new AttributeModifier(UUID.randomUUID(),"x",0.5,Operation.MULTIPLY_BASE));
    s.addTransientModifier(new AttributeModifier(UUID.randomUUID(),"y",1.0,Operation.MULTIPLY_TOTAL));
    double w=RuneEffects.statWithoutRune(s); check("không Rune với ×1.5 ×2",w,30);
    RuneEffects.syncAttribute(s,List.of(might)); check("FinalStat = 30 + (1+6)",s.getValue(),37);
    RuneEffects.syncAttribute(s,List.of(might)); check("idempotent với multiply",s.getValue(),37);
    // Giới hạn 100
    AttributeInstance h=new AttributeInstance(str,x->{}); h.setBaseValue(95);
    RuneEffects.syncAttribute(h,List.of(might)); check("STR 95 + Might kẹp 100",h.getValue(),100);
    // CON 5 + Vitality -> HP/Stamina = CON*4 (công thức DerivedStatHandler)
    AttributeInstance c=new AttributeInstance(con,x->{}); c.setBaseValue(5);
    RuneEffects.syncAttribute(c,List.of(vit)); check("CON 5 + Vitality",c.getValue(),7); check("Max HP",Math.max(1,c.getValue()*4),28); check("Max Stamina",c.getValue()*4,28);
    // Rune khác nhau độc lập (2 Rune trên cùng stat: không lãi kép) -- giả lập một Rune STR thứ hai
    RuneDefinition might2=RuneRegistry.register("might_test", r->r.increaseStat(RuneEffectType.STR,1).increaseStatPercent(RuneEffectType.STR,0.20).roundDown());
    AttributeInstance t=new AttributeInstance(str,x->{}); t.setBaseValue(10);
    RuneEffects.syncAttribute(t,List.of(might,might2)); check("2 Rune STR cùng nền 10 (10+3+3)",t.getValue(),16);
    // Đếm số lần callback thay đổi khi đồng bộ lại (không có thay đổi -> không gọi callback)
    int[] calls={0}; AttributeInstance q=new AttributeInstance(str,x->calls[0]++); q.setBaseValue(5);
    RuneEffects.syncAttribute(q,List.of(might)); int after=calls[0];
    RuneEffects.syncAttribute(q,List.of(might)); check("lần 2 không bắn sự kiện thay đổi",calls[0]-after,0);
    System.out.println(fail==0?"TẤT CẢ ĐẠT":fail+" LỖI"); System.exit(fail);
  }
}
