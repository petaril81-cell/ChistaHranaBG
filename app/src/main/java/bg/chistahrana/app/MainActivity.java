package bg.chistahrana.app;

import android.app.Activity;
import android.os.Bundle;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import org.json.JSONObject;
import org.json.JSONArray;
import com.google.zxing.integration.android.IntentIntegrator;
import com.google.zxing.integration.android.IntentResult;
import java.net.HttpURLConnection;
import java.net.URL;
import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

public class MainActivity extends Activity {
    LinearLayout root; TextView result; EditText search;
    int green=Color.rgb(35,130,82), dark=Color.rgb(28,45,38);

    @Override public void onCreate(Bundle b) { super.onCreate(b); build(); }
    void build() {
        ScrollView scroll=new ScrollView(this); root=new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setPadding(36,48,36,36); root.setBackgroundColor(Color.rgb(247,249,246)); scroll.addView(root); setContentView(scroll);
        TextView title=new TextView(this); title.setText("Чиста Храна BG"); title.setTextSize(28); title.setTextColor(dark); title.setTypeface(null,Typeface.BOLD); root.addView(title);
        TextView sub=new TextView(this); sub.setText("Разбери какво съдържа храната ти."); sub.setTextSize(16); sub.setTextColor(Color.DKGRAY); sub.setPadding(0,8,0,28); root.addView(sub);
        Button scan=new Button(this); scan.setText("▦  Сканирай баркод"); scan.setAllCaps(false); scan.setTextSize(18); scan.setBackgroundTintList(android.content.res.ColorStateList.valueOf(green)); scan.setTextColor(Color.WHITE); root.addView(scan); scan.setOnClickListener(v -> new IntentIntegrator(this).setPrompt("Насочи камерата към баркода").setBeepEnabled(false).setOrientationLocked(false).initiateScan());
        TextView or=new TextView(this); or.setText("или въведи баркод"); or.setPadding(0,22,0,6); root.addView(or);
        search=new EditText(this); search.setHint("Напр. 3800000000000"); search.setInputType(2); root.addView(search);
        Button find=new Button(this); find.setText("Провери продукт"); find.setAllCaps(false); root.addView(find); find.setOnClickListener(v -> {String code=search.getText().toString().trim(); if(!code.isEmpty()) loadProduct(code);});
        result=new TextView(this); result.setText("След сканиране ще видиш оценка, съставки и предупреждения.\n\nДанните за продуктите се зареждат от Open Food Facts."); result.setTextSize(16); result.setTextColor(dark); result.setPadding(0,28,0,10); root.addView(result);
        TextView note=new TextView(this); note.setText("Важно: оценката е ориентировъчен информационен сигнал, а не медицинска оценка. Разрешена добавка не означава автоматично опасна съставка."); note.setTextSize(12); note.setTextColor(Color.GRAY); note.setPadding(0,30,0,0); root.addView(note);
    }
    @Override protected void onActivityResult(int requestCode,int resultCode,Intent data) {
        super.onActivityResult(requestCode,resultCode,data); IntentResult r=IntentIntegrator.parseActivityResult(requestCode,resultCode,data);
        if(r!=null && r.getContents()!=null){ search.setText(r.getContents()); loadProduct(r.getContents()); }
    }
    void loadProduct(String barcode) {
        result.setText("Проверявам продукта...");
        new Thread(() -> {
            HttpURLConnection c=null;
            try {
                URL url=new URL("https://world.openfoodfacts.org/api/v2/product/"+barcode+".json?fields=product_name,brands,ingredients_text,additives_tags,nutriments,nova_group");
                c=(HttpURLConnection)url.openConnection(); c.setRequestMethod("GET"); c.setConnectTimeout(12000); c.setReadTimeout(12000); c.setRequestProperty("User-Agent","ChistaHranaBG/1.0 (Android)");
                InputStream in=c.getInputStream(); ByteArrayOutputStream out=new ByteArrayOutputStream(); byte[] buf=new byte[4096]; int n; while((n=in.read(buf))!=-1)out.write(buf,0,n);
                JSONObject data=new JSONObject(new String(out.toByteArray(),StandardCharsets.UTF_8));
                if(data.optInt("status",0)!=1) throw new Exception("Продуктът не е намерен в базата данни.");
                JSONObject p=data.getJSONObject("product"); String name=p.optString("product_name","Продукт без име"); String brand=p.optString("brands",""); String ingredients=p.optString("ingredients_text","Няма налична информация за съставките.");
                JSONArray additives=p.optJSONArray("additives_tags"); int count=additives==null?0:additives.length(); JSONObject nut=p.optJSONObject("nutriments"); if(nut==null)nut=new JSONObject();
                double sugar=nut.optDouble("sugars_100g",0), salt=nut.optDouble("salt_100g",0), sat=nut.optDouble("saturated-fat_100g",0);
                int score=100-Math.min(30,count*4)-(int)Math.min(25,sugar*2)-(int)Math.min(20,salt*20)-(int)Math.min(15,sat*2);
                boolean noData=Double.isNaN(nut.optDouble("sugars_100g"))||Double.isNaN(nut.optDouble("salt_100g"))||Double.isNaN(nut.optDouble("saturated-fat_100g")); int nova=p.optInt("nova_group",0); if(nova==4)score-=10; score=Math.max(0,Math.min(100,score)); final int finalScore=score; final String output="ПРОДУКТ: "+name+(brand.isEmpty()?"":"\nПроизводител: "+brand)+"\n\nОЦЕНКА: "+(noData?"Недостатъчно данни":score+" / 100\n"+grade(score))+"\n\nДобавки в базата: "+count+"\nЗахари: "+val(nut,"sugars_100g")+"\nСол: "+val(nut,"salt_100g")+"\nНаситени мазнини: "+val(nut,"saturated-fat_100g")+"\nNOVA група: "+(nova==0?"няма данни":nova)+"\n\nСЪСТАВКИ:\n"+ingredients+"\n\nЗабележка: липсваща информация не означава, че продуктът е безопасен. Оценката е предварителна и използва наличните данни.";
                runOnUiThread(() -> {result.setText(output); result.setTextColor(noData?dark:finalScore>=70?green:(finalScore>=40?Color.rgb(180,120,0):Color.RED));});
            } catch(Exception e){String msg="Не успях да намеря или заредя продукта. Провери баркода и интернет връзката.\n\n"+e.getMessage();runOnUiThread(()->result.setText(msg));}
            finally {if(c!=null)c.disconnect();}
        }).start();
    }
    String val(JSONObject n,String k){double d=n.optDouble(k);return Double.isNaN(d)?"няма данни":d+" g/100 g";}
    String grade(int s){return s>=70?"По-добър профил според наличните данни":s>=40?"Обърни внимание на състава":"Неблагоприятен хранителен профил според наличните данни";}
}
