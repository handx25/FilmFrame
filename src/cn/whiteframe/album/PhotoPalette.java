package cn.whiteframe.album;

import android.graphics.*;
import java.util.*;

/** Bounded deterministic, population-weighted palette extraction. */
public final class PhotoPalette {
    public static int[] colors(Bitmap source){
        int sampleW=Math.min(64,source.getWidth()),sampleH=Math.min(64,source.getHeight());Map<Integer,double[]> bins=new TreeMap<>();
        for(int y=0;y<sampleH;y++)for(int x=0;x<sampleW;x++){
            int c=source.getPixel(Math.min(source.getWidth()-1,(int)((x+.5)*source.getWidth()/sampleW)),Math.min(source.getHeight()-1,(int)((y+.5)*source.getHeight()/sampleH)));double alpha=Color.alpha(c)/255.0;int r=(int)Math.round(Color.red(c)*alpha+255*(1-alpha)),g=(int)Math.round(Color.green(c)*alpha+255*(1-alpha)),b=(int)Math.round(Color.blue(c)*alpha+255*(1-alpha));int key=(r>>4)<<8|(g>>4)<<4|b>>4;double[] bin=bins.get(key);if(bin==null){bin=new double[4];bins.put(key,bin);}bin[0]+=r;bin[1]+=g;bin[2]+=b;bin[3]++;
        }
        List<double[]> points=new ArrayList<>();for(double[] bin:bins.values())points.add(new double[]{bin[0]/bin[3],bin[1]/bin[3],bin[2]/bin[3],bin[3]});int k=Math.min(5,points.size());double[][] centers=new double[k][3];double[] first=points.get(0);for(double[] point:points)if(point[3]>first[3])first=point;System.arraycopy(first,0,centers[0],0,3);
        for(int i=1;i<k;i++){double best=-1;double[] chosen=first;for(double[] point:points){double distance=Double.MAX_VALUE;for(int j=0;j<i;j++)distance=Math.min(distance,distance(point,centers[j]));double score=distance*Math.sqrt(point[3]);if(score>best){best=score;chosen=point;}}System.arraycopy(chosen,0,centers[i],0,3);}
        double[] populations=new double[k];for(int iteration=0;iteration<10;iteration++){double[][] sums=new double[k][4];for(double[] point:points){int best=0;double closest=Double.MAX_VALUE;for(int i=0;i<k;i++){double d=distance(point,centers[i]);if(d<closest){best=i;closest=d;}}for(int n=0;n<3;n++)sums[best][n]+=point[n]*point[3];sums[best][3]+=point[3];}for(int i=0;i<k;i++){populations[i]=sums[i][3];if(sums[i][3]>0)for(int n=0;n<3;n++)centers[i][n]=sums[i][n]/sums[i][3];}}
        Integer[] order=new Integer[k];for(int i=0;i<k;i++)order[i]=i;Arrays.sort(order,(a,b)->Double.compare(populations[b],populations[a]));int[] colors=new int[5];for(int i=0;i<colors.length;i++){double[] c=centers[order[i%k]];colors[i]=Color.rgb((int)Math.round(c[0]),(int)Math.round(c[1]),(int)Math.round(c[2]));}return colors;
    }
    private static double distance(double[] a,double[] b){double r=a[0]-b[0],g=a[1]-b[1],blue=a[2]-b[2];return r*r*.30+g*g*.59+blue*blue*.11;}
}
