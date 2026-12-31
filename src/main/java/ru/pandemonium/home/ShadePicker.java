package ru.pandemonium.home;

import android.graphics.*;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;
import java.util.function.IntConsumer;
import static ru.pandemonium.home.Home.*;
import static ru.pandemonium.home.Rose.*;

/** Fine adjustment for one stop. Returning to the editor does not commit a theme. */
final class ShadePicker {
    final Home h;
    final float[] hsv=new float[3];
    final IntConsumer chosen;
    final Runnable cancel;
    final Slider[] sliders=new Slider[3];
    final TextView[] values=new TextView[3];
    final TextView swatch;
    final int[] spectrum=new int[7];
    ShadePicker(Home home,int color,IntConsumer chosen,Runnable cancel){
        h=home;this.chosen=chosen;this.cancel=cancel;
        Color.colorToHSV(color,hsv);swatch=h.text("",18,PAPER);swatch.setTypeface(Typeface.MONOSPACE);
        for(int i=0;i<7;i++)spectrum[i]=Color.HSVToColor(new float[]{i%6*60,1,1});
    }
    void show(int index,WindowTheme theme){
        LinearLayout box=col(h);
        box.addView(swatch,lp(MATCH,h.dp(64)));
        String[] names={"Оттенок","Насыщенность","Яркость"};
        for(int i=0;i<3;i++){
            LinearLayout header=row(h);header.setPadding(h.dp(4),h.dp(12),h.dp(4),0);
            header.addView(label(h,names[i],14,PAPER),weight());
            values[i]=label(h,"",14,BUD);values[i].setTextColor(theme.accent);header.addView(values[i],lp(WRAP,WRAP));
            box.addView(header,lp(MATCH,WRAP));
            Slider slider=sliders[i]=new Slider();
            slider.setContentDescription(names[i]+" цвета");
            slider.setMax(i==0?359:100);slider.setProgress(Math.round(hsv[i]*(i==0?1:100)));
            final int pos=i;
            slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
                public void onStartTrackingTouch(SeekBar s){}
                public void onStopTrackingTouch(SeekBar s){}
                public void onProgressChanged(SeekBar s,int value,boolean user){
                    if(user){hsv[pos]=pos==0?value:value/100f;update();}
                }
            });
            box.addView(slider,lp(MATCH,h.dp(48)));
        }
        update();
        RoseSheet sheet=new RoseSheet.Builder(h).setTitle("Цвет "+(index+1)).back(cancel).setView(box)
            .setNegativeButton("Отмена",(d,k)->cancel.run())
            .setPositiveButton("Выбрать",(d,k)->chosen.accept(Color.HSVToColor(hsv))).create();
        sheet.preview(theme);h.present(sheet);
    }
    private void update(){
        int c=Color.HSVToColor(hsv);
        swatch.setText(GradientEditor.hex(c));swatch.setTextColor(GradientEditor.foreground(c));
        GradientDrawable fill=h.rounded(c,16);fill.setStroke(1,LINE);swatch.setBackground(fill);
        sliders[0].bar.setColors(spectrum);
        sliders[1].bar.setColors(new int[]{Color.WHITE,Color.HSVToColor(new float[]{hsv[0],1,1})});
        sliders[2].bar.setColors(new int[]{Color.BLACK,Color.HSVToColor(new float[]{hsv[0],hsv[1],1})});
        for(int i=0;i<3;i++){
            values[i].setText(sliders[i].getProgress()+(i==0?"°":"%"));
            sliders[i].invalidate();
        }
    }
    private final class Slider extends SeekBar {
        final GradientDrawable bar=new GradientDrawable();
        Slider(){
            super(h);
            setBackground(null);setSplitTrack(false);setProgressDrawable(new ColorDrawable(Color.TRANSPARENT));
            int pad=h.dp(14);setPadding(pad,0,pad,0);
            GradientDrawable knob=h.rounded(0xff38132d,16);knob.setSize(h.dp(25),h.dp(25));
            knob.setStroke(h.dp(3),Color.WHITE);setThumbTintList(null);setThumb(knob);
            setThumbOffset(h.dp(12));bar.setCornerRadius(h.dp(10));
            bar.setOrientation(GradientDrawable.Orientation.LEFT_RIGHT);bar.setStroke(1,LINE);
        }
        @Override protected synchronized void onDraw(Canvas c){
            int y=getHeight()/2,m=h.dp(8);
            bar.setBounds(getPaddingLeft()-m,y-m,getWidth()-getPaddingRight()+m,y+m);
            bar.draw(c);super.onDraw(c);
        }
    }
}
