package dev.projectorsoft.tvsettings;

import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.Test;
import static org.junit.Assert.*;

public class ColorTunerStateTest {
    static class Device implements ColorTunerState.Backend {
        String context="AndroidVideo|16/0/1";
        final Map<String,String> values=new LinkedHashMap<>();
        int writes,failAt;
        String failure="reject";
        Device(){for(String key:ColorTunerState.KEYS)values.put(key,"61");values.put(ColorTunerState.ENABLE,"1");}
        public String context(){return context;}
        public String read(String key){return values.get(key);}
        public boolean write(String key,int value){
            writes++;
            if(writes==failAt) {
                if("throw".equals(failure))throw new SecurityException();
                if("partial".equals(failure))values.put(key,String.valueOf(value));
                return "ignore".equals(failure);
            }
            values.put(key,String.valueOf(value));return true;
        }
    }
    @Test public void exactHistoricalKeysAndWhitelistDoNotIncludeGainOrOffset() {
        assertEquals(21,ColorTunerState.KEYS.size());assertEquals(21,new java.util.HashSet<>(ColorTunerState.KEYS).size());
        assertTrue(ColorTunerState.KEYS.contains("tv_picture_color_tune_hue_cvan"));
        assertTrue(ColorTunerState.KEYS.contains("tv_picture_color_tune_saturation_megenta"));
        Device device=new Device();
        assertEquals(ColorTunerState.Write.INVALID,ColorTunerState.change(device,ColorTunerState.read(device),"tv_picture_color_tune_gain_red",50));
        assertEquals(0,device.writes);
    }
    @Test public void repeatSingleParameterAndMasterOffOnOffHaveRealReadback() {
        Device d=new Device();String key=ColorTunerState.KEYS.get(0);
        for(int value:new int[]{62,63,61})assertEquals(ColorTunerState.Write.SAVED,ColorTunerState.change(d,ColorTunerState.read(d),key,value));
        for(int value:new int[]{0,1,0})assertEquals(ColorTunerState.Write.SAVED,ColorTunerState.change(d,ColorTunerState.read(d),ColorTunerState.ENABLE,value));
        assertEquals("61",d.values.get(key));assertEquals("0",d.values.get(ColorTunerState.ENABLE));
    }
    @Test public void unknownContextOrSourceProfileChangeNeverWrites() {
        for(String context:new String[]{null,"","UNKNOWN","HDMI1|16/0/1","AndroidVideo|17/0/1"}) {
            Device d=new Device();ColorTunerState.Snapshot before=ColorTunerState.read(d);d.context=context;
            assertEquals(ColorTunerState.Write.STALE,ColorTunerState.change(d,before,ColorTunerState.KEYS.get(0),62));
            assertFalse(ColorTunerState.reset(d,before).complete);assertEquals(0,d.writes);
        }
    }
    @Test public void externalValueAndMasterChangeInvalidateDisplayedSnapshot() {
        for(String key:new String[]{ColorTunerState.KEYS.get(10),ColorTunerState.ENABLE}) {
            Device d=new Device();ColorTunerState.Snapshot before=ColorTunerState.read(d);d.values.put(key,"0");
            assertEquals(ColorTunerState.Write.STALE,ColorTunerState.change(d,before,ColorTunerState.KEYS.get(0),62));assertEquals(0,d.writes);
        }
    }
    @Test public void noOriginalValueDoesNotCreateBackupOrWriteOnReadButExplicitSelectionIsAllowed() {
        Device d=new Device();String key=ColorTunerState.KEYS.get(0);d.values.remove(key);
        ColorTunerState.Snapshot before=ColorTunerState.read(d);assertNull(before.values.get(key));assertEquals(0,d.writes);
        assertEquals(ColorTunerState.Write.SAVED,ColorTunerState.change(d,before,key,52));assertEquals("52",d.values.get(key));
    }
    @Test public void boundsAndReadbackRejectionPartialFailureOrExceptionsNeverReportSuccess() {
        for(String mode:new String[]{"reject","ignore","partial","throw"}) {
            Device d=new Device();d.failAt=1;d.failure=mode;String key=ColorTunerState.KEYS.get(0);
            assertEquals(ColorTunerState.Write.UNCONFIRMED,ColorTunerState.change(d,ColorTunerState.read(d),key,62));
            assertEquals("partial".equals(mode)?"62":"61",ColorTunerState.read(d).values.get(key));
        }
        Device d=new Device();for(int value:new int[]{-1,101,Integer.MAX_VALUE})assertEquals(ColorTunerState.Write.INVALID,ColorTunerState.change(d,ColorTunerState.read(d),ColorTunerState.KEYS.get(0),value));
        assertEquals(0,d.writes);
    }
    @Test public void neutralResetOnlyTouches21KeysAndLeavesMasterGainOffsetAndPictureProfileAlone() {
        Device d=new Device();d.values.put("tv_picture_color_tune_gain_red","39");d.values.put("picture_mode","16");
        ColorTunerState.Reset result=ColorTunerState.reset(d,ColorTunerState.read(d));assertTrue(result.complete);assertEquals(21,result.confirmed);assertEquals(21,d.writes);
        for(String key:ColorTunerState.KEYS)assertEquals("50",d.values.get(key));
        assertEquals("1",d.values.get(ColorTunerState.ENABLE));assertEquals("39",d.values.get("tv_picture_color_tune_gain_red"));assertEquals("16",d.values.get("picture_mode"));
    }
    @Test public void partialResetStopsAtFailureAndHasNoAutomaticReplayOnReentry() {
        Device d=new Device();d.failAt=3;
        ColorTunerState.Reset result=ColorTunerState.reset(d,ColorTunerState.read(d));assertFalse(result.complete);assertEquals(2,result.confirmed);assertEquals(3,d.writes);
        assertEquals("50",d.values.get(ColorTunerState.KEYS.get(0)));assertEquals("61",d.values.get(ColorTunerState.KEYS.get(2)));
        ColorTunerState.read(d);ColorTunerState.read(d);assertEquals(3,d.writes);
    }
}
