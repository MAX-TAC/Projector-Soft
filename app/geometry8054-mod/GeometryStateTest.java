import dev.projectorsoft.geometry.GeometryState;
public final class GeometryStateTest {
    static void check(boolean value){if(!value)throw new AssertionError();}
    public static void main(String[] args) {
        GeometryState full=GeometryState.parse(new String[]{"0","0","0","0","0","0","0","0"});
        check(full!=null && full.widthPercent()==100 && full.heightPercent()==100);
        check(full.corner(0).contains("Левый верхний"));
        check(full.corner(3).contains("Правый верхний"));
        GeometryState reduced=GeometryState.parse(new String[]{"192","108","192","108","192","108","192","108"});
        check(Math.abs(reduced.widthPercent()-80)<0.001f && Math.abs(reduced.heightPercent()-80)<0.001f);
        check(GeometryState.parse(new String[]{"bad","0","0","0","0","0","0","0"})==null);
        check(GeometryState.parse(new String[]{"-1","0","0","0","0","0","0","0"})==null);
        check(GeometryState.parse(new String[]{"481","0","0","0","0","0","0","0"})==null);
        check(GeometryState.parse(null)==null);
        check(GeometryState.parse(new String[]{"0"})==null);
        check(full.corner(-1).contains("OK"));
        check(full.offsets[0]==0); // Parsing/readout never mutates the previous snapshot.
        System.out.println("PASS geometry readout: full/reduced area, corners, missing/invalid state, no writes");
    }
}
