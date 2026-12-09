package cn.whiteframe.album;

/** Canvas ratios; export resolution is the length of the longer edge. */
public final class CanvasSpec {
    public static final String[] LABELS={"1:1","4:5","3:4","4:3","2:3","3:2","16:9","9:16","5:4","5:7","7:5","2:1","1:2","21:9","9:21","2.35:1"};
    private static final int[][] RATIOS={{1,1},{4,5},{3,4},{4,3},{2,3},{3,2},{16,9},{9,16},{5,4},{5,7},{7,5},{2,1},{1,2},{21,9},{9,21},{47,20}};
    public static final int[] DISPLAY_ORDER={0,2,3,6,7,4,5,15};
    public static double aspect(int ratio){return (double)RATIOS[ratio][0]/RATIOS[ratio][1];}
    public static int[] dimensions(int ratio,int longEdge) {
        if(ratio<0||ratio>=RATIOS.length||longEdge<1) throw new IllegalArgumentException("Invalid canvas");
        int w=RATIOS[ratio][0],h=RATIOS[ratio][1],longest=Math.max(w,h);
        return new int[]{Math.max(1,(int)Math.round((double)longEdge*w/longest)),Math.max(1,(int)Math.round((double)longEdge*h/longest))};
    }
}
