package space.muchogdps.sdk;

import java.lang.reflect.Method;
import java.util.concurrent.*;

/** Only user-triggered metadata requests. Never block the GL thread. */
final class LegacySongService implements AutoCloseable {
    private final Method poll,deliver;
    private final String endpoint;
    private final ExecutorService worker=Executors.newSingleThreadExecutor(r->{Thread t=new Thread(r,"mucho-song-api");t.setDaemon(true);return t;});
    private Future<LegacySongApi.Result> pending;
    private int slot,token;
    LegacySongService(Class<?> bridge,String endpoint)throws ReflectiveOperationException{
        this.endpoint=endpoint;
        poll=bridge.getMethod("pollSong");
        deliver=bridge.getMethod("songResult",int.class,int.class,int.class,String.class);
    }
    void tick()throws Exception{
        if(pending!=null){
            if(!pending.isDone())return;
            LegacySongApi.Result result;
            try{result=pending.get();}catch(ExecutionException e){result=new LegacySongApi.Result(LegacySongApi.UNAVAILABLE,"API request failed");}
            pending=null;
            deliver.invoke(null,slot,token,result.status,result.message);
        }
        String req=(String)poll.invoke(null);
        if(req==null)return;
        String[] p=req.split(":",-1);
        if(p.length!=4)return;
        int s=Integer.parseInt(p[0]),t=Integer.parseUnsignedInt(p[1]),source=Integer.parseInt(p[2]),id=Integer.parseInt(p[3]);
        if(s<0||s>=16||t==0||id<=0||(source!=0&&source!=1))return;
        slot=s;token=t;pending=worker.submit(()->LegacySongApi.lookup(endpoint,source,id));
    }
    public void close(){if(pending!=null)pending.cancel(true);worker.shutdownNow();}
}
