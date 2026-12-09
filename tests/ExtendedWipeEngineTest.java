package com.permanentdelete.app;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.atomic.*;
public final class ExtendedWipeEngineTest {
 static int passed;
 static final long M=WipeEngine.MIB;
 static void check(boolean b,String s){if(!b)throw new AssertionError(s);System.out.println("PASS: "+s);passed++;}
 static WipeEngine.Result run(File d,long available,long reserve,long limit){return WipeEngine.run(d,()->available,reserve,limit,()->false,(w,t)->{});}
 public static void main(String[] args)throws Exception{
  Path base=Files.createTempDirectory("oa-audit"); File dir=base.resolve("temp").toFile();dir.mkdir();
  Path keep=dir.toPath().resolve("keep.txt");byte[] contents={9,8,7,6};Files.write(keep,contents);
  try {
   check(WipeEngine.reserve(0)==5*WipeEngine.GIB,"minimum reserve");
   check(WipeEngine.reserve(256*WipeEngine.GIB)==256*WipeEngine.GIB/10,"large volume reserve");
   check(WipeEngine.headroom(Long.MIN_VALUE,2*M)==0,"invalid negative free space fails closed");
   check(WipeEngine.headroom(Long.MAX_VALUE,2*M)==Long.MAX_VALUE-2*M,"large values do not overflow");
   WipeEngine.Result a=run(dir,3*M,3*M,Long.MAX_VALUE);check(a.target==0&&a.written==0&&a.cleaned,"exact reserve boundary");
   a=run(dir,3*M,2*M,0);check(a.target==0&&a.written==0&&a.cleaned,"zero write limit");
   a=run(dir,3*M,2*M,-1);check(a.error!=null&&a.written==0&&a.cleaned,"negative limit rejected");
   a=run(dir,3*M,-1,3*M);check(a.error!=null&&a.written==0,"negative reserve rejected");
   AtomicLong observed=new AtomicLong();
   a=WipeEngine.run(dir,()->4*M,2*M,M+7,()->false,(w,t)->{if(w>0){File[] fs=dir.listFiles(WipeEngine::owned);if(fs==null||fs.length!=1||fs[0].length()!=w)throw new IllegalStateException("disk length mismatch");observed.set(w);}});
   check(a.error==null&&a.written==M+7&&observed.get()==M+7&&a.cleaned,"actual file size, partial final chunk and cleanup");
   a=WipeEngine.run(dir,()->4*M,2*M,M,()->true,(w,t)->{});check(a.cancelled&&a.written==0&&a.cleaned,"cancel before first write");
   AtomicLong writes=new AtomicLong();a=WipeEngine.run(dir,()->8*M,2*M,4*M,()->writes.get()>=2*M,(w,t)->writes.set(w));check(a.cancelled&&a.written==2*M&&a.cleaned,"cancel during writing");
   AtomicInteger probes=new AtomicInteger();a=WipeEngine.run(dir,()->probes.incrementAndGet()<3?4*M:2*M,2*M,2*M,()->false,(w,t)->{});check(a.written==0&&a.error!=null&&a.cleaned,"space falls during random buffer generation");
   a=WipeEngine.run(dir,()->{throw new IllegalStateException("simulated stat failure");},2*M,M,()->false,(w,t)->{});check(a.error!=null&&a.cleaned,"storage query exception");
   a=WipeEngine.run(dir,()->4*M,2*M,M,()->false,(w,t)->{if(w>0)throw new IllegalStateException("simulated callback failure");});check(a.error!=null&&a.written==M&&a.cleaned,"exception after write cleans up");
   Path stale=dir.toPath().resolve("overwrite-1234.tmp");Files.write(stale,contents);a=run(dir,4*M,2*M,M);check(a.cleaned&&!Files.exists(stale)&&a.error==null,"interrupted run recovery before next pass");
   Path nested=dir.toPath().resolve("overwrite-1234.tmp");Files.createDirectory(nested);Files.write(nested.resolve("important"),contents);check(WipeEngine.cleanup(dir)&&Files.exists(nested.resolve("important")),"never recursively delete folders");
   Path external=base.resolve("external");Files.createDirectory(external);Files.write(external.resolve("overwrite-999.tmp"),contents);
   Path symlink=dir.toPath().resolve("overwrite-999.tmp");Files.createSymbolicLink(symlink,external);check(WipeEngine.cleanup(dir)&&!Files.exists(symlink,LinkOption.NOFOLLOW_LINKS)&&Files.exists(external.resolve("overwrite-999.tmp")),"symlink cleanup leaves target untouched");
   Path alias=base.resolve("alias");Files.createSymbolicLink(alias,external);a=run(alias.toFile(),4*M,2*M,M);check(a.error!=null&&!a.cleaned&&Files.exists(external.resolve("overwrite-999.tmp")),"reject symlink temporary root");
   Path bad=base.resolve("not-directory");Files.write(bad,contents);a=run(bad.toFile(),4*M,2*M,M);check(a.error!=null&&!a.cleaned&&Arrays.equals(contents,Files.readAllBytes(bad)),"reject file as temporary root");
   check(Arrays.equals(contents,Files.readAllBytes(keep)),"unrelated file byte-for-byte unchanged");
   check(WipeEngine.cleanup(base.resolve("absent").toFile()),"cleanup missing folder is safe");
   // Real 257 MiB pass verifies rollover across the 256 MiB temporary-file boundary.
   Path roll=base.resolve("roll");AtomicInteger maxFiles=new AtomicInteger();
   a=WipeEngine.run(roll.toFile(),()->600*M,100*M,257*M,()->false,(w,t)->{File[] fs=roll.toFile().listFiles(WipeEngine::owned);if(fs!=null)maxFiles.accumulateAndGet(fs.length,Math::max);});
   check(a.error==null&&a.cleaned&&a.written==257*M&&maxFiles.get()==2,"257 MiB actual write crosses file rollover boundary");
   check(roll.toFile().list().length==0,"all rollover files removed");
  } finally {try(java.util.stream.Stream<Path> all=Files.walk(base)){for(Path p:all.sorted(Comparator.reverseOrder()).toArray(Path[]::new))Files.deleteIfExists(p);}}
  System.out.println("TOTAL: "+passed+" extended checks passed");
 }
}
