package cn.whiteframe.album;

import android.content.Context;
import android.graphics.Typeface;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextPaint;
import android.text.style.MetricAffectingSpan;
import android.widget.TextView;
import android.widget.Button;

/** Bundled OFL fonts: Chinese and Latin runs use separate real font weights. */
public final class AppTypography {
    private final Typeface[] chinese=new Typeface[2],latin=new Typeface[2];
    public AppTypography(Context context) {
        for(int weight=0;weight<2;weight++) {
            String suffix=weight==0?"Regular":"Semibold";
            chinese[weight]=load(context,"fonts/FilmFrameSC-"+suffix+".ttf",weight);
            latin[weight]=load(context,"fonts/FilmFrameLatin-"+suffix+".ttf",weight);
        }
    }
    private Typeface load(Context context,String file,int weight) {
        try {return Typeface.createFromAsset(context.getAssets(),file);}
        catch(RuntimeException unavailable) {return Typeface.create(weight==0?"sans-serif":"sans-serif-medium",Typeface.NORMAL);}
    }
    public Typeface chinese(boolean emphasis) {return chinese[emphasis?1:0];}
    public Typeface latin(boolean emphasis) {return latin[emphasis?1:0];}
    private boolean isChinese(int codepoint) {
        Character.UnicodeBlock block=Character.UnicodeBlock.of(codepoint);
        return block==Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS||block==Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS_EXTENSION_A||block==Character.UnicodeBlock.CJK_COMPATIBILITY_IDEOGRAPHS||block==Character.UnicodeBlock.CJK_SYMBOLS_AND_PUNCTUATION||block==Character.UnicodeBlock.HALFWIDTH_AND_FULLWIDTH_FORMS;
    }
    public CharSequence format(CharSequence source,boolean emphasis) {
        if(source==null||source.length()==0) return source;
        SpannableString result=new SpannableString(source);
        int start=0; boolean script=isChinese(Character.codePointAt(source,0));
        for(int at=Character.charCount(Character.codePointAt(source,0));at<=source.length();) {
            boolean next=at<source.length()&&isChinese(Character.codePointAt(source,at));
            if(at==source.length()||next!=script) {
                result.setSpan(new FontSpan(script?chinese(emphasis):latin(emphasis)),start,at,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                start=at; script=next;
            }
            if(at==source.length()) break;
            at+=Character.charCount(Character.codePointAt(source,at));
        }
        return result;
    }
    public static final class FontSpan extends MetricAffectingSpan {
        public final Typeface font;
        FontSpan(Typeface font) {this.font=font;}
        private void apply(TextPaint paint) {paint.setTypeface(font);paint.setFakeBoldText(false);paint.setTextSkewX(0);}
        @Override public void updateDrawState(TextPaint paint) {apply(paint);}
        @Override public void updateMeasureState(TextPaint paint) {apply(paint);}
    }
    public static final class Label extends TextView {
        private AppTypography typography; private boolean emphasis;
        public Label(Context context,AppTypography typography,boolean emphasis) {
            super(context);this.typography=typography;this.emphasis=emphasis;setTypeface(typography.latin(emphasis));setElegantTextHeight(false);
        }
        @Override public void setText(CharSequence text,BufferType type) {super.setText(typography==null?text:typography.format(text,emphasis),type);}
    }
    public static final class Control extends Button {
        private AppTypography typography;
        public Control(Context context,AppTypography typography) {super(context);this.typography=typography;setTypeface(typography.latin(true));setElegantTextHeight(false);}
        @Override public void setText(CharSequence text,BufferType type) {super.setText(typography==null?text:typography.format(text,true),type);}
    }
}
