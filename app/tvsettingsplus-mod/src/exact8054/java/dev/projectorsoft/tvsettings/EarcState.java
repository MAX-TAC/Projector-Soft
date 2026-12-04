package dev.projectorsoft.tvsettings;

/** Global eARC Auto/Off contract. It does not report a live audio link. */
final class EarcState {
    static final String KEY="sound_earc";
    static final class Snapshot {
        final Integer mode,cec;
        Snapshot(Integer mode,Integer cec){this.mode=mode;this.cec=cec;}
        boolean valid(){return (Integer.valueOf(0).equals(mode)||Integer.valueOf(1).equals(mode)) && (Integer.valueOf(0).equals(cec)||Integer.valueOf(1).equals(cec));}
        boolean same(Snapshot other){return other!=null && java.util.Objects.equals(mode,other.mode) && java.util.Objects.equals(cec,other.cec);}
    }
    interface Backend {
        Snapshot read();
        int setDriver(boolean enabled) throws Exception;
        void enableCec() throws Exception;
        boolean store(int value);
    }
    enum Result { SAVED, STALE, CONFIRM_CEC, UNCONFIRMED }
    static Result change(Backend backend,Snapshot shown,boolean enabled,boolean consent) {
        try {
            if(shown==null || !shown.valid() || !shown.same(backend.read()))return Result.STALE;
            int requested=enabled?0:1;
            if(shown.mode==requested)return Result.SAVED;
            if(enabled && shown.cec==0 && !consent)return Result.CONFIRM_CEC;
            // Same order as the complete OEM EarcFragment callback.
            if(backend.setDriver(enabled)!=0)return Result.UNCONFIRMED;
            if(enabled)backend.enableCec();
            if(!backend.store(requested))return Result.UNCONFIRMED;
            Snapshot after=backend.read();
            return after!=null && Integer.valueOf(requested).equals(after.mode)
                    && (!enabled || Integer.valueOf(1).equals(after.cec))?Result.SAVED:Result.UNCONFIRMED;
        } catch(Exception | LinkageError error){return Result.UNCONFIRMED;}
    }
}
