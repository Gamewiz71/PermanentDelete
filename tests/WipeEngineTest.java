package com.permanentdelete.app;
import java.io.*;
import java.nio.file.*;
import java.util.concurrent.atomic.AtomicLong;
public final class WipeEngineTest {
    static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    public static void main(String[] args)throws Exception{
        File dir=Files.createTempDirectory("permanentdelete-test").toFile();
        File unrelated=new File(dir,"keep.txt");Files.write(unrelated.toPath(),new byte[]{1,2,3});
        AtomicLong written=new AtomicLong();
        long mib=WipeEngine.MIB;
        WipeEngine.Result a=WipeEngine.run(dir,()->8*mib-written.get(),2*mib,3*mib,()->false,(w,t)->written.set(w));
        check(a.written==3*mib&&a.cleaned&&a.error==null,"normal pass");
        check(unrelated.exists()&&Files.readAllBytes(unrelated.toPath())[0]==1,"unrelated file retained");
        written.set(0);
        WipeEngine.Result b=WipeEngine.run(dir,()->8*mib-written.get(),2*mib,6*mib,()->written.get()>=mib,(w,t)->written.set(w));
        check(b.cancelled&&b.written==mib&&b.cleaned,"cancel cleanup");
        written.set(0);
        WipeEngine.Result c=WipeEngine.run(dir,()->written.get()==0?8*mib:2*mib,2*mib,6*mib,()->false,(w,t)->written.set(w));
        check(c.written==mib&&c.cleaned&&c.error!=null,"dynamic low-space stop");
        WipeEngine.Result d=WipeEngine.run(dir,()->mib,2*mib,6*mib,()->false,(w,t)->{});
        check(d.target==0&&d.written==0&&d.cleaned,"below reserve");
        File stale=new File(dir,"overwrite-1234.tmp");Files.write(stale.toPath(),new byte[]{4});
        check(WipeEngine.cleanup(dir)&&!stale.exists()&&unrelated.exists(),"stale cleanup");
        check(WipeEngine.reserve(128*WipeEngine.GIB)==128*WipeEngine.GIB/10,"reserve");
        Files.delete(unrelated.toPath());Files.delete(dir.toPath());
        System.out.println("PASS: 6 checks (normal write, unrelated file protection, cancellation, low storage, stale cleanup, reserve calculation)");
    }
}
