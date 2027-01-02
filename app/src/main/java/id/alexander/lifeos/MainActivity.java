package id.alexander.lifeos;

import android.Manifest;
import id.alexander.lifeos.FinanceLogic.Catalog;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import org.json.*;

public class MainActivity extends Activity {
    static final int BG=0xff0c121d,CARD=0xff172232,CARD2=0xff233348,WHITE=0xfff4f7ff,
        MUTED=0xffb3c3d6,MINT=0xff82e6c8,RED=0xffffaeae,LINE=0xff304157,INK=0xff102b36;
    static final String[] TABS={"Beranda","Rutinitas","Uang","Catatan","Pengaturan"};
    static final String[] SHORT={"Beranda","Rutin","Uang","Catatan","Atur"};
    int shown=-1;
    String expanded="";
    ScrollView scrollPage;
    boolean animateRing, resetScroll, onlyPending, moneyAssets;
    int assetTab;
    final AssetScreen assets=new AssetScreen(this);
    int savedY;
    boolean compact(){return getResources().getConfiguration().screenWidthDp<360||getResources().getConfiguration().fontScale>1.17f;}
    boolean wide(){return getResources().getConfiguration().screenWidthDp>=700&&getResources().getConfiguration().fontScale<=1.3f;}
    int size(){return getResources().getConfiguration().screenWidthDp;}
    void icon(LinearLayout parent,int symbol,int tint,int diameter){
        parent.addView(LifeVisuals.icon(this,symbol,tint),new LinearLayout.LayoutParams(dp(diameter),dp(diameter)));
    }
    void tappable(View view,int color,int radius,String desc,Runnable tap){
        view.setBackground(LifeVisuals.touch(bg(color,radius),false));
        view.setContentDescription(desc);view.setFocusable(true);view.setOnClickListener(v->tap.run());
    }
    LinearLayout iconButton(int symbol,String label,Runnable tap){return iconButton(symbol,MINT,label,tap);}
    LinearLayout iconButton(int symbol,int tint,String label,Runnable tap){
        LinearLayout b=row();b.setGravity(Gravity.CENTER);
        b.setMinimumWidth(dp(48));b.setMinimumHeight(dp(48));
        icon(b,symbol,tint,22);tappable(b,android.graphics.Color.TRANSPARENT,24,label,tap);
        return b;
    }
    static final String[] CATEGORIES={"Pagi","Kebersihan","Ibadah","Produktif","Kesehatan","Keuangan","Refleksi","Tidur","Lainnya"};
    static final String[] TYPES={"Pemasukan","Pengeluaran","Tabung nikah","Tarik dana nikah","Pindah saldo / top up"};
    static final String[] TYPE_KEYS={"income","expense","save","withdraw","transfer"};

    static final String[] READINESS={"Rutinitas tidur dan kebersihan stabil","Ibadah dan disiplin harian terjaga","Penghasilan mencukupi kebutuhan pokok","Rencana anggaran rumah tangga","Dana darurat sesuai kebutuhan","Rencana tempat tinggal","Komunikasi & kesiapan emosional","Visi bersama calon pasangan","Rencana pernikahan sesuai kemampuan"};
    Store store; LinearLayout root, content; int tab=0; LocalDate habitDay=LocalDate.now(),journalDay=LocalDate.now();
    boolean ready=false, updateBusy=false; TextView heading; static final DateTimeFormatter HUMAN=DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", new Locale("id","ID"));
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        store=new Store(this);Reminders.channel(this);FinanceInbox.channel(this);MealReminders.scheduleAll(this);
        AssetReminder.channel(this);AssetReminder.schedule(this);PriceClient.schedule(this,false);
        if(b!=null){
            pendingOverlay=b.getBoolean("pendingOverlay",false);tab=b.getInt("tab",0);onlyPending=b.getBoolean("pending");savedY=b.getInt("y");expanded=b.getString("panel","");moneyAssets=b.getBoolean("moneyAssets");assetTab=b.getInt("assetTab");
            habitDay=LocalDate.parse(b.getString("habit",Logic.today()));
            journalDay=LocalDate.parse(b.getString("journal",Logic.today()));
        }
        else tab=getIntent().getIntExtra("tab",0);
        tab=Math.max(0,Math.min(4,tab));
        ready=true;
        UpdateClient.schedule(this);
        File pendingUpdate=UpdateClient.readyFile(this);
        if(pendingUpdate.exists())try{UpdateClient.verify(this,pendingUpdate,null);}catch(Exception e){pendingUpdate.delete();}
        startupUpdateCheck();Inspiration.sync(this,false);
    }
    final SharedPreferences.OnSharedPreferenceChangeListener actions=(prefs,key)->{
        if("enabled".equals(key)&&prefs==FocusService.prefs(this)){
            if(ready&&scrollPage!=null&&tab==4)render();
            return;
        }
        if("financeEvent".equals(key)){
            if(ready&&scrollPage!=null&&(tab==0||tab==2||tab==4))render();
            return;
        }
        if(!"remoteReminder".equals(key)||store==null)return;
        // Merge just the checks. Keep objects being edited in an open dialog intact.
        Store.put(store.data,"dayDone",new Store(this).map("dayDone"));
        if(tab<=2)render();
    };
    private final Handler dayHandler=new Handler(Looper.getMainLooper());
    private LocalDate shownDay;
    private final Runnable dayCheck=new Runnable(){
        public void run(){
            LocalDate now=LocalDate.now();
            if(!now.equals(shownDay)){shownDay=now;if(ready&&(tab==0||tab==2))render();}
            dayHandler.postDelayed(this,30000);
        }
    };
    @Override protected void onStart(){
        shownDay=LocalDate.now();dayHandler.postDelayed(dayCheck,30000);
        super.onStart();getSharedPreferences("lifeos",0).registerOnSharedPreferenceChangeListener(actions);
        FocusService.prefs(this).registerOnSharedPreferenceChangeListener(actions);
    }
    @Override protected void onStop(){
        dayHandler.removeCallbacks(dayCheck);
        FocusService.prefs(this).unregisterOnSharedPreferenceChangeListener(actions);
        getSharedPreferences("lifeos",0).unregisterOnSharedPreferenceChangeListener(actions);super.onStop();
    }
    @Override protected void onResume(){super.onResume();if(ready){PaymentNotificationListener.reconnect(this);resumeOverlay();store.reload();render();handleLaunch();assets.catchUp();}}
    @Override protected void onNewIntent(Intent i){super.onNewIntent(i);setIntent(i);resetScroll=true;tab=Math.max(0,Math.min(4,i.getIntExtra("tab",0)));habitDay=LocalDate.now();store.reload();render();handleLaunch();}
    void handleLaunch(){Intent i=getIntent();if(i.getBooleanExtra("assets",false)){i.removeExtra("assets");openAssets(AssetScreen.SUMMARY);return;}if(i.getBooleanExtra("routinePanel",false)){i.removeExtra("routinePanel");openSettings("Pengingat rutin");return;}if(Intent.ACTION_SEND.equals(i.getAction())){receiveReceipt(i);return;}if(i.getBooleanExtra("updateCheck",false)){i.removeExtra("updateCheck");openSettings("Pembaruan aplikasi");checkUpdate(true);return;}String draft=i.getStringExtra("draftId");int slot=i.getIntExtra("mealSlot",-1);i.removeExtra("draftId");i.removeExtra("mealSlot");if(draft!=null){JSONObject d=FinanceInbox.draft(this,draft);if(d!=null){tab=2;render();reviewDraft(d);}}else if(slot>=0&&slot<2){tab=2;render();mealEntry(slot);}}
    @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putBoolean("pendingOverlay",pendingOverlay);b.putInt("tab",tab);b.putBoolean("moneyAssets",moneyAssets);b.putInt("assetTab",assetTab);b.putBoolean("pending",onlyPending);b.putInt("y",scrollPage==null?0:scrollPage.getScrollY());
        b.putString("panel",expanded);b.putString("habit",habitDay.toString());b.putString("journal",journalDay.toString());}
    int dp(float n){return (int)(getResources().getDisplayMetrics().density*n+0.5f);}
    LinearLayout vertical(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    GradientDrawable bg(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
    TextView txt(String value,int size,int color,boolean bold){TextView t=new TextView(this);t.setText(value);t.setTextSize(size);t.setTextColor(color);if(bold)t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));t.setIncludeFontPadding(true);return t;}
    void gap(LinearLayout l,int height){View v=new View(this);l.addView(v,new LinearLayout.LayoutParams(1,dp(height)));}
    void hgap(LinearLayout l,int width){View v=new View(this);l.addView(v,new LinearLayout.LayoutParams(dp(width),1));}
    void add(LinearLayout l,View v){l.addView(v,new LinearLayout.LayoutParams(-1,-2));}
    void weight(LinearLayout l,View v){l.addView(v,new LinearLayout.LayoutParams(0,-2,1));}
    void divider(LinearLayout l){View v=new View(this);v.setBackgroundColor(LINE);l.addView(v,new LinearLayout.LayoutParams(-1,dp(1)));}
    LinearLayout card(LinearLayout parent){LinearLayout l=vertical();l.setBackground(bg(CARD,22));int pad=dp(compact()?13:16);l.setPadding(pad,dp(12),pad,dp(10));add(parent,l);gap(parent,10);return l;}
    void tintAction(Button b,int color,int text,boolean light){
        // Inset the painted shape only. The full button stays touchable.
        b.setBackground(new android.graphics.drawable.InsetDrawable(
            LifeVisuals.touch(bg(color,18),light),0,dp(6),0,dp(6)));
        b.setTextColor(text);b.setPadding(dp(12),dp(10),dp(12),dp(10));
    }
    Button action(String label,boolean primary,Runnable click){
        Button b=new Button(this);b.setText(label);b.setTextSize(13);b.setAllCaps(false);
        b.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        b.setMinHeight(dp(48));b.setMinimumHeight(dp(48));b.setMinWidth(dp(48));b.setMinimumWidth(dp(48));
        b.setSingleLine(false);b.setIncludeFontPadding(false);b.setStateListAnimator(null);
        tintAction(b,primary?MINT:android.graphics.Color.TRANSPARENT,primary?INK:0xffa9d6ff,primary);
        b.setOnClickListener(v->click.run());return b;
    }
    void button(LinearLayout parent,String label,boolean primary,Runnable click){
        Button b=action(label,primary,click);
        if(label.contains("\n")){
            b.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);b.setTextColor(WHITE);
            b.setBackground(LifeVisuals.touch(bg(CARD2,12),false));add(parent,b);gap(parent,4);return;
        }
        View last=parent.getChildCount()==0?null:parent.getChildAt(parent.getChildCount()-1);
        ActionStrip strip;
        if(last instanceof ActionStrip)strip=(ActionStrip)last;
        else {strip=new ActionStrip(this);add(parent,strip);}
        strip.addView(b);
    }
    void section(String value,Runnable r,String label){
        LinearLayout l=row();TextView title=txt(value,18,WHITE,true);weight(l,title);
        if(r!=null){
            Button link=action(label,false,r);link.setMaxWidth(dp(Math.min(220,size()/2)));l.addView(link);
        }
        add(content,l);gap(content,r==null?8:2);
    }
    void fieldLabel(LinearLayout parent,String label){add(parent,txt(label,13,MUTED,true));gap(parent,3);}
    void notice(LinearLayout parent,String s){add(parent,txt(s,13,MUTED,false));gap(parent,6);}
    void show(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    void go(int n){if(n!=4){expanded="";priorPanel="";}tab=n;resetScroll=true;render();}
    void openAssets(int view){moneyAssets=true;assetTab=view;go(2);}
    /** Amounts on Beranda and Uang follow the eye button. Forms always show real numbers. */
    String cash(long n){return AssetScreen.hidden(this)?AssetScreen.MASK:Logic.money(n);}
    void openSettings(String panel){priorPanel="";expanded=panel;go(4);}
    void todayHabits(){habitDay=LocalDate.now();onlyPending=false;go(1);}
    String greeting(){
        int h=LocalTime.now().getHour();
        return (h<4?"Selamat malam":h<11?"Selamat pagi":h<15?"Selamat siang":h<18?"Selamat sore":"Selamat malam");
    }
    void header(){
        LinearLayout head=row(),title=vertical();
        TextView date=txt(LocalDate.now().format(HUMAN).toUpperCase(new Locale("id","ID")),11,MINT,true);
        date.setLetterSpacing(.09f);add(title,date);gap(title,4);
        String name=store.data.optString("name","Pengguna").trim();
        String[] titles={greeting()+(name.equals("Pengguna")||name.isEmpty()?"":", "+name),"Rutinitas","Keuangan","Catatan diri","Pengaturan"};
        heading=txt(titles[tab],compact()?23:26,WHITE,true);heading.setLetterSpacing(-.025f);
        add(title,heading);weight(head,title);hgap(head,8);
        head.addView(iconButton(LifeVisuals.WATCH,"Pengaturan smartwatch",()->openSettings("Smartwatch")));
        add(content,head);gap(content,12);
    }
    void navigation(){
        LinearLayout nav=row();nav.setBackgroundColor(CARD);
        int pad=Math.max(4,(size()-640)/2);
        nav.setPadding(dp(pad),dp(4),dp(pad),dp(4));
        boolean textFits=size()>=300&&getResources().getConfiguration().fontScale<=1.4f;
        for(int i=0;i<TABS.length;i++){
            final int n=i;boolean selected=i==tab;
            LinearLayout item=vertical();item.setGravity(Gravity.CENTER);item.setSelected(selected);
            item.setMinimumHeight(dp(48));item.setPadding(0,dp(3),0,dp(3));
            icon(item,i,selected?MINT:MUTED,22);
            if(textFits){
                gap(item,3);TextView label=txt(SHORT[i],11,selected?MINT:MUTED,true);
                label.setGravity(Gravity.CENTER);add(item,label);
            }
            item.setTooltipText(TABS[i]);
            tappable(item,selected?0xff1e3b3d:CARD,16,TABS[i],()->go(n));weight(nav,item);
        }
        root.addView(nav,new LinearLayout.LayoutParams(-1,-2));
    }
    void render(){
        boolean same=shown==tab&&!resetScroll;
        int y=same&&scrollPage!=null?scrollPage.getScrollY():savedY;
        savedY=0;animateRing=!same;shown=tab;resetScroll=false;
        historyAnchor=null;root=vertical();root.setBackgroundColor(BG);
        root.setOnApplyWindowInsetsListener((view,insets)->{
            if(Build.VERSION.SDK_INT>=30){
                android.graphics.Insets bars=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
                view.setPadding(bars.left,bars.top,bars.right,bars.bottom);
            }else view.setPadding(insets.getSystemWindowInsetLeft(),insets.getSystemWindowInsetTop(),insets.getSystemWindowInsetRight(),insets.getSystemWindowInsetBottom());
            return insets;
        });
        getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
        ScrollView s=new ScrollView(this);scrollPage=s;s.setFillViewport(true);s.setVerticalScrollBarEnabled(false);
        content=vertical();int side=Math.max(compact()?12:18,(size()-(wide()&&tab==0?1040:640))/2);
        content.setPadding(dp(side),dp(18),dp(side),dp(22));s.addView(content,new ScrollView.LayoutParams(-1,-2));
        root.addView(s,new LinearLayout.LayoutParams(-1,0,1));header();
        if(tab==0)home();else if(tab==1)habits();else if(tab==2)finance();else if(tab==3)notes();else settings();
        View border=new View(this);border.setBackgroundColor(LINE);root.addView(border,new LinearLayout.LayoutParams(-1,dp(1)));
        navigation();setContentView(root);root.requestApplyInsets();
        if(y>0)s.post(()->s.scrollTo(0,y));
    }
    void progress(LinearLayout l,int p){
        ProgressBar bar=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);bar.setProgress(Math.min(Math.max(p,0),100));bar.setProgressTintList(ColorStateList.valueOf(MINT));bar.setProgressBackgroundTintList(ColorStateList.valueOf(LINE));l.addView(bar,new LinearLayout.LayoutParams(-1,dp(12)));
    }
    String pct(int[] a){return a[1]==0?"0%":Math.round(a[0]*100f/a[1])+"%";}
    String dateLabel(LocalDate d){return d.format(HUMAN);}
    void metric(LinearLayout l,String title,String value,int tint){
        LinearLayout m=vertical();m.setPadding(dp(12),dp(12),dp(12),dp(12));m.setBackground(bg(CARD2,13));add(m,txt(title,12,MUTED,false));gap(m,3);TextView amount=txt(value,compact()||value.length()>11?14:17,tint,true);add(m,amount);weight(l,m);
    }
    TextView amountLabel(String value,int max,int color){
        TextView t=txt(value,max,color,true);
        t.setLetterSpacing(-.035f);t.setIncludeFontPadding(false);
        // Keep the full rupiah value readable, even when wrapping is necessary.
        if(value.length()>10){
            float width=dp(Math.min(size(),640)-(max>20?76:90))/(max>20?1f:2f);
            if(max<=20&&(size()<330||getResources().getConfiguration().fontScale>1.25f))width*=2;
            float measured=t.getPaint().measureText(value);
            if(measured>width)t.setTextSize(Math.max(max>20?19:13,max*width/measured));
        }
        return t;
    }
    void quick(LinearLayout group,int symbol,String label,int tint,Runnable tap){
        LinearLayout item=vertical();item.setGravity(Gravity.CENTER);item.setMinimumHeight(dp(48));item.setPadding(dp(2),dp(5),dp(2),dp(5));
        LinearLayout badge=row();badge.setGravity(Gravity.CENTER);
        badge.setBackground(bg((tint&0x00ffffff)|0x25000000,16));
        icon(badge,symbol,tint,22);item.addView(badge,new LinearLayout.LayoutParams(dp(44),dp(44)));gap(item,5);
        TextView title=txt(label,12,WHITE,true);title.setGravity(Gravity.CENTER);add(item,title);
        tappable(item,BG,13,label,tap);weight(group,item);
    }
    void focusCard(LinearLayout parent){
        LocalDate day=LocalDate.now();int[] p=store.progress(day);
        LinearLayout c=card(parent),line=row(),info=vertical();
        int diameter=compact()?56:64;
        LifeVisuals.Ring ring=new LifeVisuals.Ring(this,p[1]==0?0:p[0]/(float)p[1],animateRing);
        TextView number=txt(pct(p),20,MINT,true);number.setGravity(Gravity.CENTER);
        number.setAutoSizeTextTypeUniformWithConfiguration(10,20,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        ring.addView(number,new FrameLayout.LayoutParams(dp(diameter-20),dp(diameter-20),Gravity.CENTER));
        line.addView(ring,new LinearLayout.LayoutParams(dp(diameter),dp(diameter)));hgap(line,14);
        add(info,txt("Rutinitas hari ini",17,WHITE,true));gap(info,3);
        add(info,txt(p[0]+" dari "+p[1]+" selesai",14,MUTED,false));weight(line,info);
        icon(line,LifeVisuals.OUT,MINT,18);add(c,line);
        tappable(line,CARD,14,"Rutinitas hari ini, "+p[0]+" dari "+p[1]+" selesai. Buka daftar",this::todayHabits);
        JSONObject next=Logic.firstPending(store.arr("habits"),store.map("dayDone").optJSONObject(day.toString()),day);
        if(next==null)return;
        gap(c,10);divider(c);gap(c,7);LinearLayout task=row();LinearLayout desc=vertical();
        add(desc,txt("Belum selesai  ·  "+next.optString("time"),12,MUTED,true));gap(desc,3);
        add(desc,txt(next.optString("title"),15,WHITE,true));weight(task,desc);hgap(task,6);
        task.addView(iconButton(LifeVisuals.ROUTINE,"Tandai selesai, "+next.optString("title"),()->{
            if(day.equals(LocalDate.now())){
                String id=next.optString("id");store.done(day.toString(),id,true);Reminders.dismiss(this,id);
                show("Selesai. Bisa dibatalkan di Rutinitas.");
            }
            render();
        }));add(c,task);
    }
    void balanceSummary(long[] totals){
        LinearLayout c=card(content),head=row();
        weight(head,txt("Saldo tersedia",14,MUTED,true));assets.eye(head);add(c,head);
        add(c,amountLabel(cash(totals[0]),26,totals[0]>=0?WHITE:RED));gap(c,10);
        LinearLayout r=row();
        metric(r,"Masuk hari ini",cash(totals[2]),MINT);hgap(r,8);
        metric(r,"Keluar hari ini",cash(totals[3]),RED);add(c,r);
    }
    LinearLayout shortcuts(){
        LinearLayout r=row();add(content,r);gap(content,12);return r;
    }
    void home(){
        long[] t=Logic.totals(store.data.optLong("opening"),store.arr("transactions"),Logic.today());
        new BudgetScreen(this).render(content,t);
        sessionCard();
        LocalDate d=LocalDate.now();
        LinearLayout shortcuts=shortcuts();
        quick(shortcuts,LifeVisuals.WALLET,"Belanja",0xffffbf95,()->txDialog(null,1));
        quick(shortcuts,LifeVisuals.EDIT,"Jurnal",MINT,()->{journalDay=LocalDate.now();journalDialog();});
        quick(shortcuts,LifeVisuals.MOON,"Tidur",0xffc3b3ff,()->sleepDialog(null));
        quick(shortcuts,LifeVisuals.GRAPH,"Tren",0xff95caff,()->report(30));
        int pending=FinanceInbox.drafts(this).length();
        if(pending>0){
            LinearLayout card=card(content),inbox=row();
            weight(inbox,txt(pending+" transaksi menunggu konfirmasi",15,WHITE,true));
            inbox.addView(action("Tinjau",true,this::inboxDialog));add(card,inbox);
        }
        if(wide()){
            LinearLayout group=row(),left=vertical(),right=vertical();group.setGravity(Gravity.TOP);
            weight(group,left);hgap(group,14);weight(group,right);add(content,group);
            focusCard(left);inspirationCard(right);
        }else{focusCard(content);inspirationCard(content);}
        LinearLayout c,a;
        int enabled=0;JSONArray hh=store.arr("habits");for(int i=0;i<hh.length();i++)if(hh.optJSONObject(i).optBoolean("notify"))enabled++;
        if(enabled==0||!Reminders.canPost(this,Reminders.CHANNEL)){
            c=card(content);add(c,txt("Jadikan rutinitas otomatis",16,WHITE,true));notice(c,"Aktifkan pengingat dan izinkan notifikasi dari HP.");button(c,"Siapkan pengingat",true,()->openSettings("Pengingat rutin"));
        }
        assets.home(content);
        if(store.data.has("dailyBudget"))balanceSummary(t);
        LinearLayout payments=card(content);
        add(payments,txt("Catat uang",16,WHITE,true));
        button(payments,"+ Masuk",false,()->txDialog(null,0));
        button(payments,"+ Keluar",true,()->txDialog(null,1));button(payments,"Transfer",false,this::transferEntry);
        mealCard(content);
        c=card(content);add(c,txt("Dana pernikahan",14,MUTED,true));add(c,txt(cash(t[1]),24,WHITE,true));weddingReserve(c);long target=store.data.optLong("weddingTarget");if(target>0){add(c,txt("Target "+cash(target)+" · "+store.data.optString("weddingDate"),12,MUTED,false));progress(c,(int)Math.max(0,Math.min(100,100.0*t[1]/target)));}else notice(c,"Target belum diatur. Tentukan sendiri di Pengaturan.");gap(c,9);JSONObject rr=readiness();int completed=0;for(int j=0;j<READINESS.length;j++)if(rr.optBoolean(""+j))completed++;notice(c,"Kesiapan pribadi "+completed+" / "+READINESS.length+" checklist");button(c,"Atur target",false,this::goalDialog);button(c,"Kesiapan",false,this::readinessDialog);
        c=card(content);LinearLayout sleep=row();weight(sleep,txt("Ritme tidur",14,MUTED,true));sleep.addView(action(store.data.has(Logic.SESSION)?"Lihat sesi":"+ Catat",false,()->sleepDialog(null)));add(c,sleep);add(c,txt(store.data.optString("bed")+"  →  "+store.data.optString("wake"),23,WHITE,true));gap(c,6);long minutes=sleepOn(d.toString());notice(c,"Tidur tercatat hari ini: "+formatMinutes(minutes));
        growthCard();section("7 hari terakhir",()->report(7),"Evaluasi");c=card(content);a=row();for(int i=6;i>=0;i--){LocalDate date=d.minusDays(i);int[] q=store.progress(date);LinearLayout col=vertical();col.setGravity(Gravity.CENTER);TextView num=txt(pct(q),11,WHITE,true);num.setGravity(Gravity.CENTER);add(col,num);gap(col,5);LinearLayout track=vertical();track.setGravity(Gravity.BOTTOM);track.setBackground(bg(CARD2,7));LinearLayout.LayoutParams trackP=new LinearLayout.LayoutParams(dp(20),dp(49));View bar=new View(this);bar.setBackground(bg(MINT,6));track.addView(bar,new LinearLayout.LayoutParams(-1,dp(q[1]==0?0:49f*q[0]/q[1])));col.addView(track,trackP);gap(col,5);TextView day=txt(date.format(DateTimeFormatter.ofPattern("EEE",new Locale("id","ID"))),10,MUTED,false);day.setGravity(Gravity.CENTER);add(col,day);
            tappable(col,date.equals(d)?CARD2:CARD,9,dateLabel(date)+", "+pct(q)+". Buka rutinitas",()->{habitDay=date;onlyPending=false;go(1);});
            weight(a,col);}add(c,a);
    }
    void dayPicker(LinearLayout c,LocalDate day,Runnable prev,Runnable next,Runnable select){
        LinearLayout a=row();a.addView(action("‹",false,prev));hgap(a,8);TextView t=txt(dateLabel(day),14,WHITE,true);t.setGravity(Gravity.CENTER);t.setMinimumHeight(dp(48));t.setOnClickListener(v->select.run());weight(a,t);hgap(a,8);a.addView(action("›",false,next));add(c,a);gap(c,10);
    }
    void chooseDay(LocalDate day,java.util.function.Consumer<LocalDate> cb){
        new DatePickerDialog(this,(v,y,m,d)->cb.accept(LocalDate.of(y,m+1,d)),day.getYear(),day.getMonthValue()-1,day.getDayOfMonth()).show();
    }
    void habits(){
        dayPicker(content,habitDay,()->{habitDay=habitDay.minusDays(1);render();},()->{habitDay=habitDay.plusDays(1);render();},()->chooseDay(habitDay,d->{habitDay=d;render();}));
        int[] p=store.progress(habitDay);LinearLayout c=card(content);add(c,txt(p[0]+" / "+p[1]+" selesai",21,MINT,true));progress(c,p[1]==0?0:p[0]*100/p[1]);
        LinearLayout a=row();weight(a,action("+ Tambah",true,()->habitDialog(null)));hgap(a,8);weight(a,action("Kelola semua",false,()->manageHabits()));add(content,a);gap(content,12);
        List<JSONObject> rows=new ArrayList<>();JSONArray hs=store.arr("habits");for(int i=0;i<hs.length();i++){JSONObject h=hs.optJSONObject(i);if(Logic.active(h,habitDay))rows.add(h);}rows.sort(Comparator.comparing(x->x.optString("time")));
        if(!habitDay.equals(LocalDate.now()))button(content,"Kembali ke hari ini",false,this::todayHabits);
        LinearLayout filter=row();
        weight(filter,action("Semua  "+p[1],!onlyPending,()->{onlyPending=false;render();}));
        hgap(filter,8);weight(filter,action("Belum  "+(p[1]-p[0]),onlyPending,()->{onlyPending=true;render();}));
        add(content,filter);gap(content,12);
        if(rows.isEmpty())notice(content,"Tidak ada rutinitas pada tanggal ini.");
        else if(onlyPending&&p[0]==p[1])notice(content,"Semua rutinitas pada tanggal ini sudah selesai.");

        for(JSONObject h:rows){
            String id=h.optString("id"),title=h.optString("title");
            boolean done=store.done(habitDay.toString(),id);
            if(done&&onlyPending)continue;
            c=card(content);c.setPadding(dp(7),dp(5),dp(7),dp(5));
            LinearLayout line=row();CheckBox cb=new CheckBox(this);
            cb.setButtonTintList(ColorStateList.valueOf(done?MINT:MUTED));cb.setChecked(done);
            cb.setContentDescription(title);line.addView(cb,new LinearLayout.LayoutParams(dp(48),dp(48)));
            LinearLayout desc=vertical();desc.setMinimumHeight(dp(48));desc.setGravity(Gravity.CENTER_VERTICAL);
            TextView task=txt(title,16,done?MUTED:WHITE,true);
            if(done)task.setPaintFlags(task.getPaintFlags()|android.graphics.Paint.STRIKE_THRU_TEXT_FLAG);
            add(desc,task);gap(desc,3);
            add(desc,txt(h.optString("time")+"  ·  "+h.optString("category")+(h.optBoolean("notify")?"  ·  Diingatkan":""),12,MUTED,false));
            weight(line,desc);desc.setOnClickListener(v->cb.toggle());
            line.addView(iconButton(LifeVisuals.EDIT,"Edit "+title,()->habitDialog(h)));add(c,line);
            cb.setOnCheckedChangeListener((v,b)->{
                store.done(habitDay.toString(),id,b);
                if(b&&habitDay.equals(LocalDate.now()))Reminders.dismiss(this,id);
                render();
            });
        }
    }
    void manageHabits(){
        LinearLayout f=dialogBody();JSONArray a=store.arr("habits");for(int i=0;i<a.length();i++){JSONObject h=a.optJSONObject(i);button(f,h.optString("time")+"\n"+h.optString("title"),false,()->{if(activeDialog!=null)activeDialog.dismiss();habitDialog(h);});}openDialog("Semua rutinitas",f,"Tutup",()->true,null);
    }
    AlertDialog activeDialog;
    LinearLayout dialogBody(){LinearLayout f=vertical();f.setPadding(dp(19),dp(12),dp(19),dp(10));return f;}
    interface Submit { boolean run() throws Exception; }
    void openDialog(String title,LinearLayout f,String positive,Submit submit,Runnable delete){
        ScrollView scroll=new ScrollView(this);scroll.addView(f);
        AlertDialog.Builder b=new AlertDialog.Builder(this).setTitle(title).setView(scroll).setPositiveButton(positive,null).setNegativeButton("Batal",null);
        if(delete!=null)b.setNeutralButton("Hapus",null);
        AlertDialog dialog=b.create();activeDialog=dialog;dialog.setOnShowListener(v->{dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(q->{try{if(submit.run()){dialog.dismiss();render();}}catch(Exception e){show(e.getMessage()==null?"Data tidak valid.":e.getMessage());}});if(delete!=null)dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(q->confirm("Hapus data?","Data ini akan dihapus dari perangkat.",()->{delete.run();dialog.dismiss();render();}));});dialog.show();
    }
    void confirm(String title,String msg,Runnable yes){new AlertDialog.Builder(this).setTitle(title).setMessage(msg).setNegativeButton("Batal",null).setPositiveButton("Ya",(d,w)->yes.run()).show();}
    EditText input(LinearLayout f,String label,String value,int type,boolean multi){fieldLabel(f,label);EditText e=new EditText(this);e.setTextColor(WHITE);e.setHintTextColor(MUTED);e.setTextSize(16);e.setInputType(type);e.setText(value);e.setSingleLine(!multi);if(multi)e.setMinLines(3);e.setPadding(dp(10),dp(8),dp(10),dp(8));e.setMinimumHeight(dp(48));e.setBackground(bg(CARD2,12));add(f,e);gap(f,12);return e;}
    String text(EditText e){return e.getText().toString().trim();}
    Spinner spinner(LinearLayout f,String label,String[] items,int selected){fieldLabel(f,label);Spinner sp=new Spinner(this);ArrayAdapter<String> adapter=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,items);adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);sp.setMinimumHeight(dp(48));sp.setAdapter(adapter);sp.setSelection(Math.max(0,selected));add(f,sp);gap(f,9);return sp;}
    int find(String[] options,String s){for(int i=0;i<options.length;i++)if(options[i].equals(s))return i;return 0;}
    Button clock(LinearLayout f,String label,String value){fieldLabel(f,label);Button b=action(value,false,()->{});b.setOnClickListener(v->{LocalTime t=LocalTime.parse(b.getText());new TimePickerDialog(this,(x,h,m)->b.setText(String.format(Locale.ROOT,"%02d:%02d",h,m)),t.getHour(),t.getMinute(),true).show();});tintAction(b,CARD2,WHITE,false);f.addView(b,new LinearLayout.LayoutParams(-2,-2));gap(f,4);return b;}
    Button calendar(LinearLayout f,String label,String value){fieldLabel(f,label);Button b=action(value,false,()->{});b.setOnClickListener(v->chooseDay(LocalDate.parse(b.getText().toString()),d->b.setText(d.toString())));tintAction(b,CARD2,WHITE,false);f.addView(b,new LinearLayout.LayoutParams(-2,-2));gap(f,4);return b;}
    void habitDialog(JSONObject existing){
        LinearLayout f=dialogBody();EditText title=input(f,"Nama rutinitas",existing==null?"":existing.optString("title"),InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES,false);Spinner cat=spinner(f,"Kategori",CATEGORIES,existing==null?0:find(CATEGORIES,existing.optString("category")));Button time=clock(f,"Jam pengingat (WIB / jam perangkat)",existing==null?"07:00":existing.optString("time"));fieldLabel(f,"Hari pengulangan");
        LinearLayout days=row();String[] labels={"Sen","Sel","Rab","Kam","Jum","Sab","Min"};CheckBox[] checks=new CheckBox[7];String mask=existing==null?"1111111":existing.optString("days","1111111");
        for(int i=0;i<7;i++){LinearLayout cell=vertical();cell.setGravity(Gravity.CENTER);TextView l=txt(labels[i],11,MUTED,true);l.setGravity(Gravity.CENTER);add(cell,l);CheckBox b=new CheckBox(this);b.setButtonTintList(ColorStateList.valueOf(MINT));b.setChecked(mask.charAt(i)=='1');b.setContentDescription(labels[i]);checks[i]=b;cell.addView(b,new LinearLayout.LayoutParams(-2,-2));weight(days,cell);}add(f,days);Switch sw=new Switch(this);sw.setText("Aktifkan pengingat");sw.setTextColor(WHITE);sw.setChecked(existing==null||existing.optBoolean("notify"));add(f,sw);gap(f,8);notice(f,"Jam salat tidak dihitung otomatis; atur sendiri sesuai jadwal setempat.");
        openDialog(existing==null?"Rutinitas baru":"Edit rutinitas",f,"Simpan",()->{
            if(text(title).isEmpty())throw new Exception("Isi nama rutinitas.");StringBuilder bits=new StringBuilder();for(CheckBox cb:checks)bits.append(cb.isChecked()?'1':'0');if(bits.toString().equals("0000000"))throw new Exception("Pilih minimal satu hari.");
            JSONObject h=existing==null?Store.obj("id",Store.id()):existing;
            Store.put(h,"title",text(title));Store.put(h,"category",cat.getSelectedItem().toString());Store.put(h,"time",time.getText().toString());Store.put(h,"days",bits.toString());Store.put(h,"notify",sw.isChecked());
            if(existing==null)store.arr("habits").put(h);store.save();Reminders.schedule(this,h);if(sw.isChecked())requestNotifications();return true;
        },existing==null?null:()->{Reminders.cancel(this,existing.optString("id"));store.delete("habits",existing.optString("id"));});
    }
    /** Money kept for the wedding inside wallets, next to the older "Tabung nikah" fund. */
    void weddingReserve(LinearLayout c){
        long n=0;for(Map.Entry<String,java.math.BigDecimal> e:AssetLogic.reserved(store.data,AssetLogic.WEDDING).entrySet())if(e.getKey().startsWith("kas|"))n+=e.getValue().longValue();
        if(n>0)notice(c,"Ditambah "+cash(n)+" yang dicadangkan di dompet. Lihat Uang → Aset → Tujuan.");
    }
    void moneyTabs(){
        LinearLayout r=row();r.setBackground(bg(CARD2,17));r.setPadding(dp(3),0,dp(3),0);
        for(int i=0;i<2;i++){
            boolean view=i==1,on=moneyAssets==view;
            Button b=action(view?"Aset":"Catatan uang",on,()->{moneyAssets=view;resetScroll=true;render();});
            b.setSelected(on);if(!on)b.setTextColor(MUTED);weight(r,b);
        }
        add(content,r);gap(content,10);
    }
    View historyAnchor;
    void finance(){
        moneyTabs();
        if(moneyAssets){assets.render(content);return;}
        long[] t=Logic.totals(store.data.optLong("opening"),store.arr("transactions"),Logic.today());
        new BudgetScreen(this).render(content,t);
        LinearLayout a=shortcuts();
        quick(a,LifeVisuals.IN,"Masuk",MINT,()->txDialog(null,0));
        quick(a,LifeVisuals.OUT,"Keluar",0xffffbb96,()->txDialog(null,1));
        quick(a,LifeVisuals.SWAP,"Transfer",0xffadbdff,this::transferEntry);
        quick(a,LifeVisuals.JOURNAL,"Tempel",0xffa7d9ff,this::importDialog);
        LinearLayout c=card(content),inbox=row();
        int count=FinanceInbox.drafts(this).length();
        weight(inbox,txt("Usulan transaksi",17,WHITE,true));
        inbox.addView(iconButton(LifeVisuals.SETTINGS,"Atur deteksi pembayaran",()->openSettings("Deteksi notifikasi transaksi")));
        add(c,inbox);
        LinearLayout state=row();
        boolean active=FinanceInbox.capture(this)&&FinanceInbox.listenerAllowed(this)&&PaymentNotificationListener.linked();
        View dot=new View(this);dot.setBackground(bg(active?MINT:0xffffc48b,5));
        state.addView(dot,new LinearLayout.LayoutParams(dp(8),dp(8)));hgap(state,7);
        weight(state,txt(PaymentNotificationListener.status(this),13,active?MINT:0xffffc48b,true));
        state.addView(txt(count+" menunggu",12,MUTED,false));add(c,state);gap(c,5);
        if(count>0)button(c,"Tinjau ("+count+")",true,this::inboxDialog);
        if(count>=200)notice(c,"Tinjau atau hapus usulan lama agar transaksi baru bisa diterima.");
        if(FinanceInbox.capture(this)&&FinanceInbox.listenerAllowed(this)){
            button(c,PaymentNotificationListener.linked()?"Periksa notif aktif":"Sambungkan & periksa",false,()->PaymentNotificationListener.scan(this));
            String diagnostic=PaymentNotificationListener.diagnostic();
            if(!diagnostic.isEmpty())notice(c,diagnostic);
        }
        else button(c,"Atur deteksi",false,()->openSettings("Deteksi notifikasi transaksi"));
        if(store.data.has("dailyBudget"))balanceSummary(t);
        LinearLayout jump=row();
        jump.addView(action("Riwayat transaksi  ↓",false,()->{
            if(historyAnchor!=null)scrollPage.smoothScrollTo(0,historyAnchor.getTop());
        }));
        add(content,jump);
        LinearLayout manage=card(content);
        add(manage,txt("Kelola pilihan",16,WHITE,true));
        for(String kind:Catalog.GROUPS)button(manage,groupTitle(kind),false,()->catalogPicker(kind,null));
        mealCard(content);
        section("Saldo dompet",()->openingDialog(),"Atur saldo awal");c=card(content);Map<String,Long> wallet=FinanceLogic.wallets(store.data);
        Set<String> usedWallets=new HashSet<>();
        JSONArray history=store.arr("transactions");
        for(int wi=0;wi<history.length();wi++){
            JSONObject entry=history.optJSONObject(wi);
            usedWallets.add(FinanceLogic.account(entry));usedWallets.add(entry.optString("dest"));
        }
        for(String account:Catalog.ids(store.data,"account",true)){
            long value=wallet.get(account);
            if(value==0&&(FinanceLogic.UNKNOWN.equals(account)||Catalog.hidden(store.data,"account",account)||
                (!Catalog.custom("account",account)&&!usedWallets.contains(account))))continue;
            LinearLayout line=row();weight(line,txt(labelOf("account",account),14,WHITE,true));
            TextView number=txt(cash(value),14,value>=0?MINT:RED,true);number.setGravity(Gravity.END);weight(line,number);
            add(c,line);gap(c,8);
        }
        button(c,"Kelola dompet",false,()->catalogPicker("account",null));
        notice(c,"Saldo berdasarkan catatan, bukan saldo bank langsung. Pindah saldo antar akun tidak menambah pemasukan atau pengeluaran.");button(c,"+ Pindah saldo / top up",false,()->txDialog(null,4));
        c=card(content);add(c,txt("Dana pernikahan",15,MUTED,true));add(c,txt(cash(t[1]),25,MINT,true));weddingReserve(c);long target=store.data.optLong("weddingTarget",0);if(target>0){notice(c,"Target "+cash(target)+" · "+store.data.optString("weddingDate"));progress(c,(int)Math.min(100,Math.max(0,100.0*t[1]/target)));notice(c,"Kurang "+cash(Math.max(0,target-t[1])));}else notice(c,"Belum ada target nominal.");
        a=row();weight(a,action("+ Tabung",true,()->txDialog(null,2)));hgap(a,8);weight(a,action("Tarik",false,()->txDialog(null,3)));add(c,a);
        section("Ringkasan bulan ini",null,"");String prefix=YearMonth.now().toString();long income=0,expense=0;JSONArray arr=store.arr("transactions");List<JSONObject> list=new ArrayList<>();
        for(int i=0;i<arr.length();i++){JSONObject o=arr.optJSONObject(i);list.add(o);if(o.optString("date").startsWith(prefix)){if(o.optString("type").equals("income"))income+=o.optLong("amount");if(o.optString("type").equals("expense"))expense+=o.optLong("amount");}}
        c=card(content);a=row();metric(a,"Pemasukan",cash(income),MINT);hgap(a,8);metric(a,"Pengeluaran",cash(expense),RED);add(c,a);gap(c,10);add(c,txt("Selisih  "+cash(income-expense),16,income>=expense?MINT:RED,true));long goal=store.data.optLong("incomeGoal");if(goal>0){notice(c,"Target pemasukan "+cash(goal));progress(c,(int)Math.max(0,Math.min(100,100.0*income/goal)));}
        historyAnchor=new View(this);content.addView(historyAnchor,new LinearLayout.LayoutParams(1,1));
        section("Riwayat transaksi",()->txDialog(null,0),"+ Catat");
        for(JSONObject record:list){
            if(record.optInt("parser")<2&&(!record.optString("originId").isEmpty()||"Impor teks".equals(record.optString("source")))){
                notice(content,"Cek nominal dan jenis catatan dari notifikasi atau impor lama. Kata seperti “ke” pernah terbaca sebagai pengali ribuan. Ketuk catatan untuk mengoreksi.");
                break;
            }
        }Collections.reverse(list);list.sort((x,y)->y.optString("date").compareTo(x.optString("date")));
        if(list.isEmpty())notice(content,"Belum ada transaksi. Tambahkan saldo awal di Pengaturan jika diperlukan.");
        c=card(content);
        if(list.isEmpty())add(c,txt("Mulai dengan mencatat uang hari ini.",14,MUTED,false));
        for(int i=0;i<list.size();i++){JSONObject o=list.get(i);if(AssetLogic.cashType(o.optString("type"))){assetLine(c,o);if(i<list.size()-1)divider(c);continue;}int type=find(TYPE_KEYS,o.optString("type"));LinearLayout line=row();line.setPadding(0,dp(9),0,dp(9));LinearLayout desc=vertical();String note=o.optString("note");add(desc,txt(note.isEmpty()?labelOf("category",o.optString("category")):note,15,WHITE,true));add(desc,txt(o.optString("date")+" · "+TYPES[type]+" · "+labelOf("category",o.optString("category"))+" · "+labelOf("account",FinanceLogic.account(o))+(type==4?" → "+labelOf("account",o.optString("dest",FinanceLogic.UNKNOWN)):"")+" · "+labelOf("channel",o.optString("channel","Manual")),11,MUTED,false));weight(line,desc);boolean plus=type==0||type==3;weight(line,txt((type==4?"↔ ":plus?"+":"−")+cash(o.optLong("amount")),14,type==4?MUTED:plus?MINT:RED,true));line.setOnClickListener(v->txDialog(o,type));add(c,line);if(i<list.size()-1)divider(c);}
        gap(content,8);notice(content,"Transfer dana nikah hanya memindahkan uang dari saldo tersedia, bukan pengeluaran bulanan. Ini pencatatan manual, bukan rekening bank.");
    }
    /** Wallet side of an asset transaction. It opens the asset form, so both sides stay equal. */
    void assetLine(LinearLayout c,JSONObject o){
        String type=o.optString("type");boolean in=type.equals(AssetLogic.SELL);
        LinearLayout line=row(),desc=vertical();line.setPadding(0,dp(9),0,dp(9));
        add(desc,txt(o.optString("note"),15,WHITE,true));
        add(desc,txt(o.optString("date")+" · "+(type.equals(AssetLogic.BUY)?"Pembelian aset":in?"Penjualan aset":"Biaya aset")+" · "+labelOf("account",FinanceLogic.account(o)),11,MUTED,false));weight(line,desc);
        weight(line,txt((in?"+":"−")+cash(o.optLong("amount")),14,in?MINT:WHITE,true));
        line.setOnClickListener(v->assets.open(o.optString("asset")));add(c,line);
    }
    long amount(EditText e,boolean allowZero)throws Exception{
        String s=text(e).replace(".","").replace(" ","");
        if(s.isEmpty()&&allowZero)return 0L;
        if(!s.matches("[0-9]+"))throw new Exception("Masukkan nominal rupiah tanpa tanda negatif.");
        long n=Long.parseLong(s);if(n>1000000000000L||(!allowZero&&n==0))throw new Exception("Nominal harus valid (maksimum Rp1 triliun).");return n;
    }
    // A scrolling body keeps the confirmation controls visible above the keyboard.
    final class Sheet {
        final Dialog dialog=new Dialog(MainActivity.this);
        final LinearLayout body=vertical(),footer=row();
        final ScrollView scroll=new ScrollView(MainActivity.this);
        final TextView error=txt("",13,RED,false);
        Sheet(String heading){
            dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
            LinearLayout surface=vertical();surface.setBackground(bg(BG,26));
            int side=dp(compact()?12:18);surface.setPadding(side,dp(8),side,dp(9));
            LinearLayout title=row();weight(title,txt(heading,20,WHITE,true));
            title.addView(action("Tutup",false,dialog::dismiss));add(surface,title);
            scroll.setVerticalScrollBarEnabled(false);scroll.addView(body);
            surface.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
            error.setVisibility(View.GONE);error.setPadding(0,dp(5),0,dp(5));add(surface,error);add(surface,footer);
            dialog.setContentView(surface);
            Window window=dialog.getWindow();
            window.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));
            window.setGravity(Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);
            window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
            window.setDimAmount(.56f);
        }
        void showSheet(){
            dialog.show();dialog.getWindow().setLayout(Math.min(dp(560),dp(size()-12)),-2);
        }
        void fail(Exception ex){
            error.setText(ex.getMessage()==null?"Periksa isian.":ex.getMessage());
            error.setVisibility(View.VISIBLE);
        }
        void submit(String label,Submit save,Runnable delete){
            if(delete!=null){
                Button remove=action("Hapus",false,()->confirm("Hapus catatan?","Catatan ini akan dihapus dari perangkat.",()->{
                    delete.run();dialog.dismiss();render();
                }));remove.setTextColor(RED);footer.addView(remove);hgap(footer,8);
            }
            weight(footer,action(label,true,()->{
                try{if(save.run()){dialog.dismiss();render();}}catch(Exception e){fail(e);}
            }));
            showSheet();
        }
    }
    String labelOf(String kind,String key){return Catalog.label(store.data,kind,key);}
    String groupTitle(String kind){
        return kind.equals("account")?"Dompet":kind.equals("category")?"Kategori":"Cara bayar";
    }
    LinearLayout tile(LinearLayout parent){
        LinearLayout l=vertical();l.setBackground(bg(CARD,18));
        l.setPadding(dp(12),dp(3),dp(12),dp(3));add(parent,l);gap(parent,9);return l;
    }
    final class MoneyField {
        final LinearLayout line=row();
        final TextView selected=txt("",15,WHITE,true);
        final String title,kind;
        String key;
        Runnable onChange=()->{};
        MoneyField(LinearLayout parent,String title,String kind,String initial){
            this.title=title;this.kind=kind;key=initial;
            line.setMinimumHeight(dp(50));line.setPadding(dp(2),dp(5),dp(2),dp(5));
            TextView label=txt(title,13,MUTED,false);label.setMaxWidth(dp(compact()?94:120));
            line.addView(label);hgap(line,8);selected.setGravity(Gravity.END);weight(line,selected);
            hgap(line,6);icon(line,LifeVisuals.DOWN,MUTED,16);add(parent,line);
            sync();
        }
        void sync(){
            String value;
            if(kind.equals("date"))value=LocalDate.parse(key).format(DateTimeFormatter.ofPattern("d MMM yyyy",new Locale("id","ID")));
            else if(kind.equals("meal"))value=key;
            else {
                if(key.startsWith("@")&&!Catalog.known(store.data,kind,key))key="";
                value=labelOf(kind,key);
                if(Catalog.hidden(store.data,kind,key))value+=" (arsip)";
                if(FinanceLogic.UNKNOWN.equals(key)||key.isEmpty())value="Pilih";
            }
            selected.setText(value);selected.setTextColor(value.equals("Pilih")?MINT:WHITE);
            tappable(line,CARD,10,title+", "+value,()->{
                if(kind.equals("date"))chooseDay(LocalDate.parse(key),d->choose(d.toString()));
                else if(kind.equals("meal"))new AlertDialog.Builder(MainActivity.this).setTitle(title)
                    .setItems(FinanceLogic.MEALS,(d,i)->choose(FinanceLogic.MEALS[i])).show();
                else catalogPicker(kind,this);
            });
        }
        void choose(String id){key=id;sync();onChange.run();}
    }
    void catalogPicker(String kind,MoneyField target){
        Sheet sheet=new Sheet((target==null?"Kelola ":"Pilih ")+groupTitle(kind).toLowerCase(new Locale("id","ID")));
        Runnable draw=()->{
            LinearLayout body=sheet.body;body.removeAllViews();
            LinearLayout list=tile(body);
            boolean archived=false;
            for(String id:Catalog.ids(store.data,kind,true)){
                if(FinanceLogic.UNKNOWN.equals(id))continue;
                boolean hidden=Catalog.hidden(store.data,kind,id);
                if(hidden){archived=true;continue;}
                catalogLine(sheet,list,kind,id,target,false);
            }
            if(archived){
                fieldLabel(body,"Diarsipkan");list=tile(body);
                for(String id:Catalog.ids(store.data,kind,true))if(Catalog.hidden(store.data,kind,id))
                    catalogLine(sheet,list,kind,id,target,true);
            }
        };
        sheet.body.setTag(draw);
        weight(sheet.footer,action("+ Tambah "+groupTitle(kind).toLowerCase(new Locale("id","ID")),true,()->editChoice(sheet,kind,null,target)));
        draw.run();sheet.showSheet();
    }
    void catalogLine(Sheet sheet,LinearLayout list,String kind,String id,MoneyField target,boolean hidden){
        if(list.getChildCount()>0)divider(list);
        LinearLayout line=row();String name=labelOf(kind,id);
        boolean picked=target!=null&&target.key.equals(id);
        TextView label=txt((picked?"✓   ":"")+name,15,picked?MINT:hidden?MUTED:WHITE,true);
        label.setGravity(Gravity.CENTER_VERTICAL);label.setMinimumHeight(dp(48));
        Runnable edit=()->editChoice(sheet,kind,id,target);
        Runnable select=()->{target.choose(id);sheet.dialog.dismiss();};
        tappable(label,CARD,10,name,target==null||hidden?edit:select);
        weight(line,label);line.addView(iconButton(LifeVisuals.EDIT,"Edit "+name,edit));add(list,line);
    }
    boolean linkedWallet(String key){
        for(JSONArray list:new JSONArray[]{FinanceInbox.sources(this),FinanceInbox.drafts(this)})
            for(int i=0;i<list.length();i++){
                JSONObject item=list.optJSONObject(i);
                if(key.equals(item.optString("account"))||key.equals(item.optString("dest")))return true;
            }
        return false;
    }
    void editChoice(Sheet parent,String kind,String id,MoneyField target){
        boolean create=id==null;
        String title=groupTitle(kind).toLowerCase(new Locale("id","ID"));
        Sheet editor=new Sheet((create?"Tambah ":"Edit ")+title);
        EditText name=input(editor.body,"Nama "+title,create?"":labelOf(kind,id),InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_CAP_WORDS,false);
        name.setHint(kind.equals("account")?"Contoh: Tabungan liburan":kind.equals("category")?"Contoh: Perawatan motor":"Contoh: Autodebet");
        name.setSelection(name.length());
        final EditText opening;
        if(kind.equals("account")){
            long before=create?0:FinanceLogic.openings(store.data).optLong(id);
            fieldLabel(editor.body,"Saldo awal sebelum transaksi");
            opening=moneyInput(editor.body,before==0?"":Long.toString(before));
            if(!create&&Catalog.hidden(store.data,kind,id))opening.setEnabled(false);
            if(!create)notice(editor.body,"Saldo sekarang "+Logic.money(FinanceLogic.wallets(store.data).get(id))+". Mengubah saldo awal juga mengubah saldo sekarang.");
        }else opening=null;
        Runnable changed=()->{
            editor.dialog.dismiss();
            ((Runnable)parent.body.getTag()).run();
            if(target!=null){target.sync();target.onChange.run();}
            render();
        };
        boolean archived=!create&&Catalog.hidden(store.data,kind,id);
        if(!create){
            boolean canDelete=Catalog.custom(kind,id)&&!Catalog.used(store.data,kind,id)&&(!kind.equals("account")||!linkedWallet(id));
            notice(editor.body,"Perubahan nama berlaku juga di riwayat. Arsip menyembunyikan pilihan tanpa menghapus catatan.");
            button(editor.body,archived?"Pulihkan":"Arsipkan",false,()->{
                try{
                    store.reload();Catalog.save(store.data,kind,id,labelOf(kind,id),!archived);saveChoices();
                    if(target!=null&&id.equals(target.key)&&!archived)target.key="";
                    changed.run();
                }catch(Exception e){store.reload();editor.fail(e);}
            });
            if(canDelete)button(editor.body,"Hapus",false,()->confirm("Hapus "+title+"?","Pilihan ini belum digunakan dalam transaksi.",()->{
                try{
                    store.reload();
                    if(kind.equals("account")&&linkedWallet(id))throw new Exception("Dompet ini terkait dengan notifikasi.");
                    Catalog.delete(store.data,kind,id);saveChoices();changed.run();
                }catch(Exception e){store.reload();editor.fail(e);}
            }));
        }
        weight(editor.footer,action(create?"Tambahkan":"Simpan nama",true,()->{
            try{
                long value=opening==null?0:amount(opening,true);
                store.reload();String saved=Catalog.save(store.data,kind,id,text(name),archived);
                if(opening!=null)Catalog.setOpening(store.data,saved,value);
                saveChoices();
                changed.run();
                if(create&&target!=null){target.choose(saved);parent.dialog.dismiss();}
            }catch(Exception e){store.reload();editor.fail(e);}
        }));
        editor.showSheet();
    }
    void saveChoices()throws Exception{
        if(!store.save()){store.reload();throw new Exception("Gagal menyimpan pilihan.");}
    }
    EditText moneyInput(LinearLayout body,String initial){
        LinearLayout line=row();line.setBackground(bg(CARD,18));line.setPadding(dp(14),dp(7),dp(10),dp(7));
        line.addView(txt("Rp",20,MINT,true));hgap(line,8);
        EditText value=new EditText(this);value.setInputType(InputType.TYPE_CLASS_NUMBER);value.setKeyListener(android.text.method.DigitsKeyListener.getInstance("0123456789."));value.setRawInputType(InputType.TYPE_CLASS_NUMBER);
        value.setHint("0");value.setContentDescription("Nominal rupiah");value.setHintTextColor(MUTED);
        value.setTextColor(WHITE);value.setTextSize(compact()?23:27);value.setSingleLine(true);
        value.setBackgroundColor(0);value.setMinHeight(dp(48));
        value.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        value.addTextChangedListener(new android.text.TextWatcher(){
            boolean busy;
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void onTextChanged(CharSequence s,int start,int before,int count){}
            public void afterTextChanged(android.text.Editable e){
                if(busy)return;
                String raw=e.toString().replace(".","");
                if(raw.isEmpty()||raw.length()>13||!raw.matches("[0-9]+"))return;
                String formatted=String.format(Locale.US,"%,d",Long.parseLong(raw)).replace(',','.');
                if(formatted.contentEquals(e))return;
                int pos=Math.max(0,value.getSelectionStart());
                int digits=e.toString().substring(0,Math.min(pos,e.length())).replace(".","").length();
                int next=0;while(next<formatted.length()&&digits>0)if(formatted.charAt(next++)!='.')digits--;
                busy=true;e.replace(0,e.length(),formatted);value.setSelection(Math.min(next,value.length()));busy=false;
            }
        });
        value.setFilters(new android.text.InputFilter[]{(src,start,end,dest,dstart,dend)->{
            if(end-start<2)return null;
            String pasted=src.subSequence(start,end).toString();
            if(pasted.matches("[0-9]+|[0-9]{1,3}(?:[.][0-9]{3})+"))return null;
            long parsed=FinanceLogic.parseNominal(pasted);
            if(parsed>0)return Long.toString(parsed);
            show("Format rupiah tidak dikenali.");return dest.subSequence(dstart,dend);
        }});
        value.setText(initial);value.setSelection(value.length());weight(line,value);add(body,line);gap(body,10);return value;
    }
    void txDialog(JSONObject existing,int initType){transactionForm(existing,null,initType,false);}
    void mealEntry(int slot){JSONObject p=Store.obj("type","expense","amount",0,"category","Makanan","meal",MealReminders.NAMES[slot],"note",MealReminders.NAMES[slot],"date",Logic.today(),"account",FinanceLogic.UNKNOWN,"source","Manual");transactionForm(null,p,1,false);}
    void reviewDraft(JSONObject d){int type=find(TYPE_KEYS,d.optString("type"));if(d.optString("type").equals("review")||d.optInt("parser")<2)type=TYPES.length;transactionForm(null,d,type,true);}
    void transferEntry(){
        Sheet sheet=new Sheet("Catat transfer");
        sheet.dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        notice(sheet.body,"Tidak ada notifikasi? Dari riwayat bank atau dompet, pilih Bagikan → Bagus Life OS. Atau tempel teks satu bukti di sini.");
        EditText raw=input(sheet.body,"Teks bukti (opsional)","",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS,true);
        raw.setHint("Transfer berhasil\nNominal Rp50.000");
        raw.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(4001)});
        raw.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        notice(sheet.body,"Kosongkan untuk mengisi sendiri. Jangan sertakan PIN atau OTP. Teks asli tidak masuk riwayat.");
        sheet.submit("Lanjut",()->{
            if(raw.length()>4000)throw new Exception("Maksimal 4.000 karakter per bukti.");
            if(text(raw).isEmpty())openReceipt(null,null);
            else openReceipt(text(raw),null);
            return true;
        },null);
    }
    void receiveReceipt(Intent intent){
        setIntent(new Intent(this,MainActivity.class));
        go(2);
        try{
            String mime=intent.getType();
            if(mime!=null&&mime.startsWith("image/")){
                Object stream=intent.getParcelableExtra(Intent.EXTRA_STREAM);
                Uri uri=stream instanceof Uri?(Uri)stream:null;
                if(uri==null&&intent.getClipData()!=null&&intent.getClipData().getItemCount()==1)
                    uri=intent.getClipData().getItemAt(0).getUri();
                if(uri==null||!"content".equals(uri.getScheme())||uri.getAuthority()==null||
                    uri.getAuthority().startsWith(getPackageName())||
                    checkUriPermission(uri,android.os.Process.myPid(),android.os.Process.myUid(),Intent.FLAG_GRANT_READ_URI_PERMISSION)!=PackageManager.PERMISSION_GRANTED)
                    throw new Exception("Gambar tidak bisa diakses. Bagikan ulang atau catat manual.");
                openReceipt(null,uri);return;
            }
            CharSequence raw=intent.getCharSequenceExtra(Intent.EXTRA_TEXT);
            if(mime==null||!mime.startsWith("text/")||raw==null||raw.length()>4000)
                throw new Exception("Bagikan teks singkat atau gambar satu bukti.");
            openReceipt(raw.toString(),null);
        }catch(Exception e){show(e instanceof RuntimeException?"Bukti tidak terbaca. Gunakan Catat transfer.":e.getMessage());}
    }
    void openReceipt(String raw,Uri image)throws Exception{
        JSONObject draft=raw==null?Store.obj("type","review","amount",0,"date",Logic.today(),"source","Bukti transaksi"):FinanceLogic.receipt(raw,LocalDate.now());
        if(draft==null)throw new Exception("Teks tidak dikenali, sensitif, atau transaksi belum pasti. Periksa mutasi dan masukkan nominal saja.");
        if(raw==null&&image==null)Store.put(draft,"source","Transfer manual");
        transactionForm(null,draft,TYPES.length,false,image);
    }
    void previewReceipt(Sheet sheet,Uri image){
        TextView status=txt("Membuka bukti…",13,MUTED,false);add(sheet.body,status);
        ImageView preview=new ImageView(this);preview.setAdjustViewBounds(true);
        preview.setMaxHeight(dp(160));preview.setContentDescription("Bukti transfer, ketuk untuk memperbesar");
        preview.setOnClickListener(v->{
            boolean small=preview.getMaxHeight()==dp(160);
            preview.setMaxHeight(small?dp(1200):dp(160));preview.requestLayout();
        });
        add(sheet.body,preview);gap(sheet.body,8);
        new Thread(()->{
            try(InputStream input=getContentResolver().openInputStream(image)){
                if(input==null)throw new IOException();
                ByteArrayOutputStream bytes=new ByteArrayOutputStream();byte[] buf=new byte[16384];int n;
                while((n=input.read(buf))!=-1){
                    if(bytes.size()+n>8*1024*1024)throw new IOException();
                    bytes.write(buf,0,n);
                }
                byte[] data=bytes.toByteArray();
                android.graphics.BitmapFactory.Options options=new android.graphics.BitmapFactory.Options();
                options.inJustDecodeBounds=true;
                android.graphics.BitmapFactory.decodeByteArray(data,0,data.length,options);
                int longest=Math.max(options.outWidth,options.outHeight);
                if(options.outWidth<=0||options.outHeight<=0||longest>16384)throw new IOException();
                options.inJustDecodeBounds=false;options.inSampleSize=1;
                while(longest/options.inSampleSize>1600)options.inSampleSize*=2;
                android.graphics.Bitmap bitmap=android.graphics.BitmapFactory.decodeByteArray(data,0,data.length,options);
                if(bitmap==null)throw new IOException();
                runOnUiThread(()->{
                    if(!sheet.dialog.isShowing()||isDestroyed())return;
                    status.setText("Ketuk gambar untuk memperbesar. Isi nominal sendiri.");
                    preview.setImageBitmap(bitmap);
                });
            }catch(Exception e){
                runOnUiThread(()->status.setText("Gambar tidak terbaca atau lebih dari 8 MB. Isi sesuai mutasi asli."));
            }
        },"receipt-preview").start();
    }
    void transactionForm(JSONObject existing,JSONObject proposal,int initType,boolean inbox){
        transactionForm(existing,proposal,initType,inbox,null);
    }
    void transactionForm(JSONObject existing,JSONObject proposal,int initType,boolean inbox,Uri image){
        boolean receipt=proposal!=null&&!inbox&&"review".equals(proposal.optString("type"));
        JSONObject initial=existing!=null?existing:proposal;
        Sheet sheet=new Sheet(receipt?"Catat transfer":existing!=null?"Edit transaksi":inbox?"Tinjau transaksi":"Catat uang");
        LinearLayout f=sheet.body;
        if(receipt){
            if(image!=null){
                sheet.dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
                previewReceipt(sheet,image);
            }
            notice(f,"Dari orang lain → Masuk. Ke orang lain → Keluar. Antar dompet sendiri → Pindah.");
            notice(f,"Cek nominal dan tanggal di mutasi asli sebelum menyimpan.");
            if(proposal.has("parser")&&proposal.optLong("amount")==0)
                notice(f,"Nominal belum pasti. Masukkan nilai transfer tanpa biaya admin.");
        }
        if(inbox){notice(f,"Usulan dari "+initial.optString("source","Notifikasi")+" · Periksa nominal, jenis, sumber uang dan kategori sebelum menyimpan.");if("review".equals(initial.optString("type")))notice(f,"Jenis transaksi belum bisa dideteksi. Pilih sendiri.");if(initial.optLong("amount")==0)notice(f,"Nominal belum pasti. Masukkan jumlah yang sesuai.");}
        if(inbox&&"Transfer ShopeePay".equals(initial.optString("note")))
            notice(f,"Dari orang lain? Pilih Pemasukan. Untuk belanja atau kirim ke orang lain, pilih Pengeluaran. Antar akun milikmu sendiri, pilih Pindah saldo dan periksa sumber serta tujuan.");
        if(inbox&&initial.optInt("parser")<2){
            add(f,txt("Usulan lama berisiko salah nominal. Isi ulang jumlah dan jenis dari bukti asli.",14,RED,true));
        }
        final int[] chosen={initType};
        LinearLayout segments=row();segments.setBackground(bg(CARD2,17));segments.setPadding(dp(3),0,dp(3),0);
        add(f,segments);gap(f,8);
        EditText a=moneyInput(f,initial==null||(inbox&&initial.optInt("parser")<2)||initial.optLong("amount")==0?"":""+initial.optLong("amount"));
        LinearLayout fields=tile(f);
        MoneyField account=new MoneyField(fields,"Dompet","account",initial==null?FinanceLogic.UNKNOWN:FinanceLogic.account(initial));
        MoneyField dest=new MoneyField(fields,"Ke dompet","account",initial==null?FinanceLogic.UNKNOWN:initial.optString("dest",FinanceLogic.UNKNOWN));
        divider(fields);
        MoneyField category=new MoneyField(fields,"Kategori","category",initial==null?"Umum":initial.optString("category","Umum"));
        MoneyField meal=new MoneyField(fields,"Makan / jajan","meal",initial==null?FinanceLogic.MEALS[0]:initial.optString("meal",FinanceLogic.mealFrom(initial.optString("note"))));
        divider(fields);
        MoneyField channel=new MoneyField(fields,"Cara bayar","channel",initial==null?"Manual":initial.optString("channel","Manual"));
        divider(fields);
        MoneyField date=new MoneyField(fields,"Tanggal","date",initial==null?Logic.today():initial.optString("date",Logic.today()));
        EditText note=new EditText(this);note.setHint("Tambahkan catatan (opsional)");note.setHintTextColor(MUTED);
        note.setTextColor(WHITE);note.setTextSize(15);note.setMinHeight(dp(48));note.setBackground(bg(CARD,15));
        note.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        note.setPadding(dp(14),dp(10),dp(14),dp(10));note.setText(initial==null?"":initial.optString("note"));
        add(f,note);gap(f,8);
        Runnable sync=()->{
            int pos=chosen[0];
            dest.line.setVisibility(pos==4?View.VISIBLE:View.GONE);
            meal.line.setVisibility(pos==1?View.VISIBLE:View.GONE);
            account.sync();dest.sync();category.sync();channel.sync();
            segments.removeAllViews();
            for(int i=0;i<3;i++){
                final int idx=i;
                String label=i==0?"Masuk":i==1?"Keluar":receipt?"Pindah":pos==4?"Pindah ▾":pos==2?"Tabung ▾":pos==3?"Tarik ▾":"Lainnya ▾";
                boolean selected=idx==pos||(idx==2&&pos>=2&&pos<TYPES.length);
                Button b=action(label,selected,()->{
                    if(idx<2){chosen[0]=idx;account.onChange.run();}
                    else if(receipt){chosen[0]=4;account.onChange.run();}
                    else new AlertDialog.Builder(this).setTitle("Jenis transaksi")
                        .setItems(new String[]{TYPES[4],TYPES[2],TYPES[3]},(d,k)->{
                            chosen[0]=k==0?4:k==1?2:3;account.onChange.run();
                        }).show();
                });
                b.setSelected(selected);b.setPadding(dp(2),dp(8),dp(2),dp(8));
                if(!selected)b.setTextColor(MUTED);
                weight(segments,b);
            }
        };
        account.onChange=dest.onChange=category.onChange=channel.onChange=sync;
        meal.onChange=()->{
            if(!meal.key.equals(FinanceLogic.MEALS[0])&&category.key.equals("Umum")&&!Catalog.hidden(store.data,"category","Makanan"))
                category.choose("Makanan");
        };
        sync.run();
        CheckBox checked=new CheckBox(this);checked.setText("Saya sudah memastikan ini bukan catatan transaksi yang sama (jika ada nominal serupa).");checked.setTextColor(WHITE);
        if(inbox||receipt){
            add(f,checked);
            checked.setVisibility(FinanceLogic.possibleDuplicate(store.arr("transactions"),initial)?View.VISIBLE:View.GONE);
        }
        sheet.submit("Simpan transaksi",()->{
            int type=chosen[0];
            if(type<0||type>=TYPES.length)throw new Exception("Pilih jenis transaksi terlebih dahulu.");
            long n=amount(a,false);String dt=date.key;if(LocalDate.parse(dt).isAfter(LocalDate.now()))throw new Exception("Tanggal transaksi tidak boleh di masa depan.");
            String ac=account.key,to=dest.key;
            if(ac.isEmpty()||category.key.isEmpty()||channel.key.isEmpty()||(type==4&&to.isEmpty()))throw new Exception("Lengkapi dompet, kategori dan cara bayar.");
            if(FinanceLogic.UNKNOWN.equals(ac)&&existing==null)throw new Exception("Pilih sumber uang: Cash, bank, atau e-wallet.");
            if(type==4&&(FinanceLogic.UNKNOWN.equals(to)||to.equals(ac)))throw new Exception("Pilih akun tujuan yang berbeda.");
            String selectedMeal=type==1?meal.key:FinanceLogic.MEALS[0];String cat=category.key;
            String id=existing==null?Store.id():existing.optString("id");String origin=inbox?proposal.optString("id"):existing==null?"":existing.optString("originId","");
            JSONObject next=Store.obj("id",id,"type",TYPE_KEYS[type],"amount",n,"date",dt,"note",text(note),"category",cat,"account",ac,"dest",type==4?to:FinanceLogic.UNKNOWN,"meal",selectedMeal,"channel",channel.key,"source",initial==null?"Manual":initial.optString("source","Manual"),"originId",origin);
            if(!origin.isEmpty()||"Impor teks".equals(next.optString("source")))Store.put(next,"parser",2);
            store.reload();
            for(String kind:Catalog.GROUPS){
                String key=next.optString(kind);
                if((key.startsWith("@")&&!Catalog.known(store.data,kind,key))||
                    (Catalog.hidden(store.data,kind,key)&&(existing==null||!key.equals(existing.optString(kind)))))
                    throw new Exception("Pilih "+groupTitle(kind).toLowerCase()+" yang aktif.");
            }
            if(type==4&&(!Catalog.known(store.data,"account",to)||(Catalog.hidden(store.data,"account",to)&&
                (existing==null||!to.equals(existing.optString("dest"))))))throw new Exception("Pilih dompet tujuan aktif.");
            JSONArray tx=store.arr("transactions");if(inbox){for(int i=0;i<tx.length();i++){JSONObject t=tx.optJSONObject(i);if(!origin.isEmpty()&&origin.equals(t.optString("originId"))){FinanceInbox.remove(this,origin);show("Usulan sudah pernah dicatat.");return true;}}
                if(FinanceInbox.draft(this,origin)==null)throw new Exception("Usulan sudah tidak tersedia.");
            }
            if(inbox||receipt){
                if(FinanceLogic.possibleDuplicate(tx,next)&&!checked.isChecked()){
                    checked.setVisibility(View.VISIBLE);checked.requestFocus();sheet.scroll.post(()->sheet.scroll.fullScroll(View.FOCUS_DOWN));
                    throw new Exception("Ada nominal sejenis pada tanggal yang sama. Cek riwayat, lalu centang konfirmasi bila berbeda.");
                }
            }
            JSONArray replacement=new JSONArray();boolean found=false;for(int i=0;i<tx.length();i++){JSONObject old=tx.optJSONObject(i);if(id.equals(old.optString("id"))){replacement.put(next);found=true;}else replacement.put(old);}
            if(existing==null)replacement.put(next);else if(!found)throw new Exception("Transaksi sudah tidak tersedia.");
            long[] t=Logic.totals(store.data.optLong("opening"),replacement,Logic.today());if(t[1]<0)throw new Exception("Saldo dana pernikahan tidak cukup.");
            if(type==2&&t[0]<0)throw new Exception("Saldo tersedia tidak cukup untuk menabung.");
            Store.put(store.data,"transactions",replacement);if(!store.save()){store.reload();throw new Exception("Gagal menyimpan transaksi.");}
            if(inbox)FinanceInbox.remove(this,origin);
            clearMealNotice(next);show("Transaksi tersimpan");return true;
        },existing!=null?()->{
            store.reload();JSONArray tx=store.arr("transactions"), replacement=new JSONArray();for(int i=0;i<tx.length();i++){JSONObject o=tx.optJSONObject(i);if(!existing.optString("id").equals(o.optString("id")))replacement.put(o);}
            if(Logic.totals(store.data.optLong("opening"),replacement,Logic.today())[1]<0){show("Tidak bisa menghapus: dana nikah akan menjadi negatif.");return;}Store.put(store.data,"transactions",replacement);store.save();
        }:inbox?()->FinanceInbox.remove(this,proposal.optString("id")):null);
    }
    void clearMealNotice(JSONObject d){String day=d.optString("date");for(int i=0;i<2;i++)if("expense".equals(d.optString("type"))&&MealReminders.NAMES[i].equals(d.optString("meal"))){getSystemService(NotificationManager.class).cancel("meal:"+day+":"+i,4);MealReminders.setMarked(this,day,i,false);}}
    void mealCard(LinearLayout parent){
        LinearLayout c=card(parent),head=row();weight(head,txt("Makan hari ini",16,WHITE,true));
        head.addView(action("+ Jajan",false,()->transactionForm(null,Store.obj("type","expense","amount",0,"category","Makanan","meal","Jajan / camilan","note","Jajan","date",Logic.today()),1,false)));
        add(c,head);
        for(int i=0;i<2;i++){
            final int slot=i;String day=Logic.today(),name=MealReminders.NAMES[i];
            boolean recorded=FinanceLogic.hasMeal(store.arr("transactions"),day,name);
            boolean no=MealReminders.marked(this,day,i);
            divider(c);LinearLayout line=row(),desc=vertical();
            add(desc,txt(name,14,WHITE,true));add(desc,txt(recorded?"Tercatat":no?"Tanpa biaya":MealReminders.time(this,i),12,recorded||no?MINT:MUTED,false));
            Runnable mark=()->{MealReminders.setMarked(this,day,slot,!no);render();};
            if(compact()&&!recorded){
                gap(c,6);add(c,desc);button(c,no?"Batalkan":"Tanpa biaya",false,mark);button(c,"Catat",true,()->mealEntry(slot));
            }else{
                weight(line,desc);
                if(!recorded)line.addView(action(no?"Batalkan":"Tanpa biaya",false,mark));
                line.addView(action(recorded?"+ Catat":"Catat",!recorded&&!no,()->mealEntry(slot)));add(c,line);
            }
        }
    }
    void inboxDialog(){
        LinearLayout f=dialogBody();JSONArray a=FinanceInbox.drafts(this);if(a.length()==0)notice(f,"Belum ada usulan transaksi. Aktifkan akses notifikasi atau tempel catatan transaksi.");
        for(int i=a.length()-1;i>=0;i--){JSONObject d=a.optJSONObject(i);String amount=d.optLong("amount")>0?Logic.money(d.optLong("amount")):"Nominal perlu diperiksa";button(f,d.optString("source")+" · "+amount+"\n"+d.optString("date")+" · "+d.optString("note"),false,()->{if(activeDialog!=null)activeDialog.dismiss();reviewDraft(d);});}
        openDialog("Usulan transaksi ("+a.length()+")",f,"Tutup",()->true,null);
    }
    void importDialog(){
        LinearLayout f=dialogBody();notice(f,"Tempel satu transaksi per baris, dengan tanggal bila bukan hari ini. Contoh:\n2026-12-26 makan siang 25rb cash\n2026-12-26 pemasukan Rp100.000 BRI\n2026-12-26 top up dari BRI ke DANA Rp50.000");
        EditText pasted=input(f,"Catatan transaksi","",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE,true);
        openDialog("Impor catatan uang",f,"Pratinjau",()->{
            if(text(pasted).isEmpty())throw new Exception("Tempel catatan terlebih dahulu.");String[] lines=text(pasted).split("\\r?\\n");if(lines.length>200)throw new Exception("Maksimal 200 baris sekali impor.");
            ArrayList<JSONObject> parsed=new ArrayList<>();ArrayList<Integer> rejected=new ArrayList<>();for(int i=0;i<lines.length;i++){if(lines[i].trim().isEmpty())continue;JSONObject d=FinanceLogic.importLine(lines[i],LocalDate.now());if(d==null)rejected.add(i+1);else parsed.add(d);}
            if(parsed.isEmpty())throw new Exception("Belum ada nominal/tanggal yang dapat dipahami. Gunakan satu transaksi per baris.");
            if(activeDialog!=null)activeDialog.dismiss();previewImport(parsed,rejected);return false;
        },null);
    }
    void previewImport(ArrayList<JSONObject> parsed,ArrayList<Integer> rejected){
        LinearLayout f=dialogBody();notice(f,parsed.size()+" transaksi dipahami. "+rejected.size()+" baris dilewati"+(rejected.isEmpty()?".":": "+rejected.toString()+". Perbaiki dan impor ulang jika perlu."));
        notice(f,"Pilih baris yang ingin dicatat. Baris dengan jenis/sumber belum jelas, atau kemungkinan duplikat, masuk kotak tinjau. Tidak ada uang yang dipindahkan.");
        CheckBox[] checks=new CheckBox[parsed.size()];
        for(int j=0;j<parsed.size();j++){JSONObject d=parsed.get(j);CheckBox b=new CheckBox(this);b.setTextColor(WHITE);b.setChecked(true);String ty=d.optString("type");String label=ty.equals("review")?"Jenis perlu dipilih":TYPES[find(TYPE_KEYS,ty)];b.setText(d.optString("date")+" · "+Logic.money(d.optLong("amount"))+"\n"+label+" · "+labelOf("account",FinanceLogic.account(d))+(ty.equals("transfer")?" → "+labelOf("account",d.optString("dest",FinanceLogic.UNKNOWN)):"")+"\n"+d.optString("note"));checks[j]=b;add(f,b);divider(f);}
        openDialog("Pratinjau impor",f,"Simpan pilihan",()->{
            store.reload();JSONArray tx=store.arr("transactions");ArrayList<JSONObject> queue=new ArrayList<>();int saved=0,chosen=0;
            for(int i=0;i<parsed.size();i++){if(!checks[i].isChecked())continue;chosen++;JSONObject d=parsed.get(i);String type=d.optString("type"),src=FinanceLogic.account(d),dest=d.optString("dest");
                boolean incomplete=Catalog.hidden(store.data,"account",src)||Catalog.hidden(store.data,"account",dest)||Catalog.hidden(store.data,"category",d.optString("category"))||Catalog.hidden(store.data,"channel",d.optString("channel"))||type.equals("review")||src.equals(FinanceLogic.UNKNOWN)||(type.equals("transfer")&&(dest.equals(FinanceLogic.UNKNOWN)||src.equals(dest)))||FinanceLogic.possibleDuplicate(tx,d);
                if(incomplete){queue.add(d);continue;}
                Store.put(d,"id",Store.id());Store.put(d,"originId","");tx.put(d);saved++;
            }
            if(chosen==0)throw new Exception("Pilih minimal satu transaksi.");
            int free=200-FinanceInbox.drafts(this).length();if(queue.size()>free){store.reload();throw new Exception("Kotak tinjau hampir penuh. Selesaikan usulan lama dulu.");}
            if(saved>0&&!store.save()){store.reload();throw new Exception("Gagal menyimpan impor.");}
            int queued=0;for(JSONObject d:queue)if(FinanceInbox.add(this,d,null,false)!=null)queued++;
            for(int k=0;k<tx.length();k++){JSONObject d=tx.optJSONObject(k);if(d!=null&&Logic.today().equals(d.optString("date")))clearMealNotice(d);}
            show(saved+" tersimpan · "+queued+" perlu ditinjau"+(queued<queue.size()?" · Sebagian usulan gagal disimpan.":""));return true;
        },null);
    }
    String formatMinutes(long n){if(n==0)return "0 jam";return (n/60)+" jam "+(n%60)+" menit";}
    long sleepOn(String day){long total=0;JSONArray a=store.arr("sleep");for(int i=0;i<a.length();i++){JSONObject s=a.optJSONObject(i);if(s.optString("end").startsWith(day))total+=Logic.duration(s.optString("start"),s.optString("end"));}return total;}
    void notes(){
        sessionCard();
        LinearLayout tools=row();weight(tools,action("Tulis jurnal",true,()->{journalDay=LocalDate.now();journalDialog();}));
        hgap(tools,8);weight(tools,action("Cari di arsip",false,this::journalHistory));add(content,tools);gap(content,14);
        LinearLayout c=card(content);add(c,txt("Tidur tercatat hari ini",15,MUTED,true));add(c,txt(formatMinutes(sleepOn(Logic.today())),25,MINT,true));notice(c,"Termasuk tidur malam yang berakhir hari ini dan tidur siang.");button(c,store.data.has(Logic.SESSION)?"Lihat sesi":"+ Catat tidur",true,()->sleepDialog(null));button(c,"Atur target",false,this::sleepGoals);
        section("Riwayat tidur",null,"");JSONArray a=store.arr("sleep");List<JSONObject> rows=new ArrayList<>();for(int i=0;i<a.length();i++)rows.add(a.optJSONObject(i));rows.sort((x,y)->y.optString("end").compareTo(x.optString("end")));
        c=card(content);if(rows.isEmpty())notice(c,"Belum ada sesi tidur. Catat jam mulai dan bangun.");
        for(int i=0;i<rows.size();i++){JSONObject s=rows.get(i);LinearLayout line=row();LinearLayout d=vertical();add(d,txt(s.optString("type")+" · "+formatMinutes(Logic.duration(s.optString("start"),s.optString("end"))),14,WHITE,true));add(d,txt(s.optString("start")+" → "+s.optString("end"),11,MUTED,false));if(!s.optString("note").isEmpty())notice(d,s.optString("note"));weight(line,d);line.addView(action("Edit",false,()->sleepDialog(s)));add(c,line);if(i<rows.size()-1){gap(c,8);divider(c);gap(c,8);}}
        section("Jurnal & evaluasi",null,"");
        c=card(content);dayPicker(c,journalDay,()->{journalDay=journalDay.minusDays(1);render();},()->{journalDay=journalDay.plusDays(1);render();},()->chooseDay(journalDay,d->{journalDay=d;render();}));String existing=store.map("journal").optString(journalDay.toString(),"");
        if(existing.isEmpty())notice(c,"Apa yang berjalan baik hari ini? Apa yang ingin diperbaiki besok?");else add(c,txt(existing,15,WHITE,false));
        gap(c,9);button(c,existing.isEmpty()?"Tulis jurnal":"Edit jurnal",true,()->journalDialog());
    }
    String sleepStamp(LocalDateTime t){
        LocalDate day=t.toLocalDate(),today=LocalDate.now();
        String when=day.equals(today)?"Hari ini":day.equals(today.plusDays(1))?"Besok":
            day.equals(today.minusDays(1))?"Kemarin":day.format(DateTimeFormatter.ofPattern("d MMM yyyy",new Locale("id","ID")));
        return when+" · "+t.format(Logic.CLOCK);
    }
    // Only the visible time and status need updating. Never rebuild an open form on a tick.
    void tickSleep(View owner,Runnable refresh){
        Runnable tick=new Runnable(){
            public void run(){
                refresh.run();
                owner.postDelayed(this,60000-System.currentTimeMillis()%60000+50);
            }
        };
        refresh.run();
        owner.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){
            public void onViewAttachedToWindow(View v){tick.run();}
            public void onViewDetachedFromWindow(View v){v.removeCallbacks(tick);}
        });
    }
    void sessionCard(){
        JSONObject s=store.map(Logic.SESSION);if(s==null)return;
        LinearLayout c=card(content),line=row(),copy=vertical();
        icon(line,LifeVisuals.MOON,0xffbfbaff,25);hgap(line,10);
        TextView status=txt("",16,WHITE,true),when=txt("",13,MUTED,false);
        add(copy,status);add(copy,when);weight(line,copy);
        Button open=action("Buka",true,()->sleepDialog(null));line.addView(open);add(c,line);
        LocalDateTime start=Logic.sleepStart(s);
        tickSleep(c,()->{
            boolean pending=start.isAfter(LocalDateTime.now());
            status.setText(pending?"Tidur terjadwal":s.optString("type")+" berlangsung");
            when.setText(sleepStamp(start));open.setText(pending?"Ubah":"Bangun");
        });
    }
    void sleepDialog(JSONObject existing){
        if(existing!=null){sleepEditor(existing,null);return;}
        JSONObject session=store.map(Logic.SESSION);
        if(session==null)sleepChoices(null);else sleepProgress(session);
    }
    void persistSleep()throws Exception{
        if(!store.save()){store.reload();throw new Exception("Sesi belum tersimpan. Periksa ruang penyimpanan.");}
    }
    int[] sleepType(LinearLayout parent,String initial){
        int[] selected={find(Logic.SLEEP_TYPES,initial)};
        LinearLayout choices=row();choices.setBackground(bg(CARD2,17));choices.setPadding(dp(3),0,dp(3),0);
        Button[] items=new Button[2];
        Runnable paint=()->{
            for(int i=0;i<2;i++){
                boolean on=i==selected[0];items[i].setSelected(on);
                tintAction(items[i],on?0xffc5bdff:CARD2,on?INK:MUTED,on);
            }
        };
        for(int i=0;i<2;i++){
            final int k=i;
            items[i]=action(Logic.SLEEP_TYPES[i],false,()->{selected[0]=k;paint.run();});
            weight(choices,items[i]);
        }
        paint.run();add(parent,choices);gap(parent,12);return selected;
    }
    TextView sleepOption(LinearLayout parent,int symbol,String title,boolean primary,Runnable tap){
        LinearLayout r=row();r.setMinimumHeight(dp(60));r.setPadding(dp(14),dp(10),dp(14),dp(10));
        int ink=primary?INK:WHITE;
        icon(r,symbol,primary?ink:0xffc5bdff,22);hgap(r,12);
        weight(r,txt(title,16,ink,true));hgap(r,6);
        TextView time=txt("",14,primary?ink:MUTED,true);r.addView(time);
        r.setBackground(LifeVisuals.touch(bg(primary?MINT:CARD,18),primary));
        r.setFocusable(true);r.setOnClickListener(v->tap.run());add(parent,r);gap(parent,8);return time;
    }
    void pickClock(LocalTime t,java.util.function.Consumer<LocalTime> done){
        new TimePickerDialog(this,(v,h,m)->done.accept(LocalTime.of(h,m)),t.getHour(),t.getMinute(),true).show();
    }
    void sleepChoices(JSONObject prior){
        Sheet sheet=new Sheet(prior==null?"Mulai tidur":"Ubah waktu tidur");
        int h=LocalTime.now().getHour();
        int[] kind=sleepType(sheet.body,prior==null?Logic.SLEEP_TYPES[h>=10&&h<18?1:0]:prior.optString("type"));
        java.util.function.Consumer<LocalDateTime> plan=start->{
            try{
                store.reload();
                Logic.planSleep(store.data,prior==null?null:prior.optString("id"),Store.id(),start,Logic.SLEEP_TYPES[kind[0]]);
                persistSleep();sheet.dialog.dismiss();resetScroll=true;render();
                show((start.isAfter(LocalDateTime.now())?"Tidur terjadwal · ":"Mulai tidur · ")+sleepStamp(start));
            }catch(Exception e){sheet.fail(e);}
        };
        TextView now=sleepOption(sheet.body,LifeVisuals.MOON,"Tidur sekarang",true,()->plan.accept(Logic.minute(LocalDateTime.now())));
        TextView later=sleepOption(sheet.body,LifeVisuals.WATCH,"5 menit lagi",false,()->plan.accept(Logic.minute(LocalDateTime.now()).plusMinutes(5)));
        tickSleep(sheet.body,()->{
            LocalDateTime t=LocalDateTime.now();
            now.setText(t.format(Logic.CLOCK));later.setText(t.plusMinutes(5).format(Logic.CLOCK));
        });
        sleepOption(sheet.body,LifeVisuals.EDIT,"Pilih jam tidur",false,()->{
            LocalTime at=prior==null?LocalTime.now().plusMinutes(15):Logic.sleepStart(prior).toLocalTime();
            pickClock(at,picked->{
                LocalDateTime t=Logic.nextSleep(LocalDateTime.now(),picked);
                if(t.toLocalDate().isAfter(LocalDate.now()))confirm("Jadwalkan besok?",sleepStamp(t),()->plan.accept(t));
                else plan.accept(t);
            });
        }).setText("›");
        notice(sheet.body,"Saat bangun, ketuk Bangun sekarang untuk menyimpan durasi. Jadwal ini tidak membunyikan alarm.");
        if(prior==null)add(sheet.body,action("Catat tidur yang sudah selesai",false,()->{sheet.dialog.dismiss();sleepEditor(null,null);}));
        sheet.showSheet();
    }
    void sleepProgress(JSONObject session){
        LocalDateTime start=Logic.sleepStart(session);
        Sheet sheet=new Sheet(session.optString("type"));
        LinearLayout box=tile(sheet.body);gap(box,10);
        TextView status=txt("",14,MUTED,true),total=txt("",26,MINT,true);
        add(box,status);add(box,total);gap(box,10);
        Button wake=action("Bangun sekarang",true,()->{
            try{
                JSONObject row=Store.obj("id",session.optString("id"),"start",session.optString("start"),"end",Logic.now(),"type",session.optString("type"),"note","");
                finishSleep(row,false,session);sheet.dialog.dismiss();render();
            }catch(Exception e){sheet.fail(e);}
        });
        add(sheet.body,wake);
        Button edit=action("Sesuaikan jam tidur & bangun",false,()->{sheet.dialog.dismiss();sleepEditor(null,session);});
        add(sheet.body,edit);
        Button move=action("Ubah jadwal",true,()->{sheet.dialog.dismiss();sleepChoices(session);});
        add(sheet.body,move);
        tickSleep(box,()->{
            long mins=Duration.between(start,Logic.minute(LocalDateTime.now())).toMinutes();
            boolean pending=mins<0;
            status.setText(pending?"Mulai "+sleepStamp(start):"Sejak "+sleepStamp(start));
            total.setText(pending?"Terjadwal":mins>1440?"Periksa jam bangun":mins<60?mins+" menit":formatMinutes(mins));
            wake.setVisibility(pending||mins>1440?View.GONE:View.VISIBLE);
            edit.setVisibility(pending?View.GONE:View.VISIBLE);move.setVisibility(pending?View.VISIBLE:View.GONE);
        });
        Button cancel=action("Batalkan sesi",false,()->confirm("Batalkan sesi tidur?","Sesi ini tidak akan masuk riwayat.",()->{
            try{
                store.reload();Logic.requireSession(store.data,session.optString("id"));store.data.remove(Logic.SESSION);
                persistSleep();sheet.dialog.dismiss();render();
            }catch(Exception e){sheet.fail(e);}
        }));cancel.setTextColor(RED);add(sheet.body,cancel);sheet.showSheet();
    }
    void finishSleep(JSONObject row,boolean editing,JSONObject session)throws Exception{
        store.reload();
        Logic.saveSleep(store.data,row,editing,session==null?null:session.optString("id"),LocalDateTime.now());
        persistSleep();show("Tidur tersimpan · "+formatMinutes(Logic.duration(row.optString("start"),row.optString("end"))));
    }
    void sleepEditor(JSONObject existing,JSONObject session){
        JSONObject source=existing!=null?existing:session;
        Sheet sheet=new Sheet(existing!=null?"Edit tidur":session!=null?"Selesaikan tidur":"Tidur sebelumnya");
        int[] kind=sleepType(sheet.body,source==null?Logic.SLEEP_TYPES[0]:source.optString("type"));
        LocalDateTime now=Logic.minute(LocalDateTime.now());
        LocalDateTime[] times={source==null?now.minusHours(7):Logic.sleepStart(source),
            existing==null?now:LocalDateTime.parse(existing.optString("end"),Logic.STAMP)};
        if(session!=null&&times[1].isAfter(times[0].plusDays(1)))notice(sheet.body,"Sesi sudah lebih dari sehari. Pilih tanggal dan jam bangun yang sebenarnya.");
        TextView duration=txt("",14,MINT,true);Runnable update=()->{
            long mins=Duration.between(times[0],times[1]).toMinutes();
            duration.setText(mins<=0||mins>1440?"Periksa tanggal dan jam":"Durasi · "+formatMinutes(mins));
        };
        for(int i=0;i<2;i++){
            int k=i;LinearLayout line=row();
            line.addView(txt(i==0?"Mulai":"Bangun",14,MUTED,true));hgap(line,6);
            Button date=action(times[i].toLocalDate().toString(),false,()->{}),time=action(times[i].format(Logic.CLOCK),true,()->{});
            date.setOnClickListener(v->chooseDay(times[k].toLocalDate(),d->{times[k]=d.atTime(times[k].toLocalTime());date.setText(d.toString());update.run();}));
            time.setOnClickListener(v->pickClock(times[k].toLocalTime(),t->{times[k]=times[k].toLocalDate().atTime(t);time.setText(t.format(Logic.CLOCK));update.run();}));
            weight(line,date);line.addView(time);add(sheet.body,line);
        }
        update.run();add(sheet.body,duration);gap(sheet.body,12);
        EditText note=input(sheet.body,"Catatan (opsional)",existing==null?"":existing.optString("note"),InputType.TYPE_CLASS_TEXT,false);
        sheet.submit("Simpan tidur",()->{
            JSONObject row=Store.obj("id",source==null?Store.id():source.optString("id"),"start",times[0].format(Logic.STAMP),
                "end",times[1].format(Logic.STAMP),"type",Logic.SLEEP_TYPES[kind[0]],"note",text(note));
            finishSleep(row,existing!=null,session);return true;
        },existing==null?null:()->{store.reload();store.delete("sleep",existing.optString("id"));});
    }
    void inspirationCard(LinearLayout parent){
        String[] q=Inspiration.today(this);if(q==null)return;
        LinearLayout c=card(parent),top=row();
        GradientDrawable sky=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xff2e2c50,0xff222b47,0xff1b2c40});
        sky.setCornerRadius(dp(24));c.setBackground(sky);
        icon(top,LifeVisuals.SPARK,0xffcabdff,20);hgap(top,7);
        TextView topic=txt(q[0].toUpperCase(new Locale("id","ID")),11,0xffcabdff,true);topic.setLetterSpacing(.1f);weight(top,topic);
        Button edit=action("Minat",false,this::interestDialog);tintAction(edit,0x19ffffff,WHITE,false);top.addView(edit);add(c,top);
        gap(c,1);TextView quote=txt(q[2],compact()?16:18,WHITE,true);quote.setLineSpacing(dp(2),1f);
        quote.setLetterSpacing(-.015f);add(c,quote);gap(c,3);
        LinearLayout byline=row();
        TextView author=txt("Parafrasa dari "+q[1]+"  ↗",13,MUTED,false);author.setMinimumHeight(dp(48));author.setGravity(Gravity.CENTER_VERTICAL);
        author.setOnClickListener(v->{try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(Growth.source(q[1]))));}catch(Exception e){show("Browser tidak tersedia.");}});
        weight(byline,author);hgap(byline,8);
        Button write=action("Refleksi",false,()->{journalDay=LocalDate.now();journalEditor(q[3]);});
        tintAction(write,0xffcec5ff,INK,true);byline.addView(write);add(c,byline);
    }
    void growthCard(){
        LinearLayout panel=card(content);add(panel,txt("Perkembanganmu",18,WHITE,true));gap(panel,6);
        Growth.Stats s=new Growth.Stats(store.data,LocalDate.now(),7);
        notice(panel,"7 hari terakhir • "+s.active+" hari aktif • "+s.journal+" hari menulis");progress(panel,100*s.active/7);gap(panel,12);
        add(panel,txt(s.next(7),14,WHITE,false));gap(panel,12);button(panel,"Lihat tren  →",false,()->report(30));
    }
    void interestDialog(){
        LinearLayout f=dialogBody();notice(f,"Pilih satu atau beberapa topik. Refleksi berganti setiap hari dan akan berulang setelah koleksi habis.");
        int mask=store.data.optInt("interests",15);CheckBox[] choices=new CheckBox[4];
        for(int i=0;i<4;i++){CheckBox b=new CheckBox(this);b.setText(Growth.topics[i]);b.setTextColor(WHITE);b.setChecked((mask&(1<<i))!=0);choices[i]=b;add(f,b);}
        openDialog("Minat saya",f,"Simpan",()->{int selected=0;for(int i=0;i<4;i++)if(choices[i].isChecked())selected|=1<<i;if(selected==0)throw new Exception("Pilih sedikitnya satu topik.");Store.put(store.data,"interests",selected);return store.save();},null);
    }
    void report(int days){
        LocalDate today=LocalDate.now();Growth.Stats s=new Growth.Stats(store.data,today,days),old=new Growth.Stats(store.data,today.minusDays(days),days);
        LinearLayout f=dialogBody(),period=row();
        for(int n:new int[]{7,30,90,365}){weight(period,action(n==365?"1 th":n+" h",n==days,()->{activeDialog.dismiss();report(n);}));if(n!=365)hgap(period,4);}add(f,period);gap(f,12);
        notice(f,today.minusDays(days-1).format(HUMAN)+" – "+today.format(HUMAN));
        add(f,txt("Hari aktif   "+s.active+" / "+days,17,WHITE,true));progress(f,100*s.active/days);gap(f,6);
        notice(f,s.checks+" centang • "+s.journal+" hari menulis jurnal");
        notice(f,"Periode "+days+" hari sebelumnya • "+old.active+" hari aktif, "+old.journal+" hari menulis.");
        notice(f,"Hari aktif berarti minimal satu centang. Hari kosong berarti belum ada catatan.");
        gap(f,5);divider(f);gap(f,10);add(f,txt("Arus uang tercatat",16,MINT,true));
        notice(f,"Masuk  "+Logic.money(s.income)+"\nKeluar  "+Logic.money(s.spent)+"\nSelisih  "+Logic.money(s.income-s.spent)+"\n"+s.daysMoney+" hari dengan pemasukan atau pengeluaran");
        if(s.biggest>0)notice(f,"Terbesar • "+s.category+"  "+Logic.money(s.biggest));
        if(old.daysMoney>0)notice(f,"Pengeluaran periode sebelumnya "+Logic.money(old.spent)+" • "+old.daysMoney+" hari tercatat");
        notice(f,s.nights==0?"Belum ada catatan tidur malam.":"Rata-rata "+formatMinutes(s.minutes/s.nights)+" per sesi • "+s.nights+" sesi tidur malam");
        if(days==365){add(f,txt("Hari aktif per bulan",16,MINT,true));LocalDate start=today.minusDays(364);for(LocalDate d=start;!d.isAfter(today);d=d.withDayOfMonth(1).plusMonths(1)){
            LocalDate end=d.withDayOfMonth(d.lengthOfMonth());if(end.isAfter(today))end=today;int count=(int)(end.toEpochDay()-d.toEpochDay()+1),hits=0;
            for(int i=0;i<count;i++){JSONObject o=store.map("dayDone").optJSONObject(d.plusDays(i).toString());if(o!=null&&o.length()>0)hits++;}
            notice(f,d.format(DateTimeFormatter.ofPattern("MMM yyyy",new Locale("id","ID")))+"   "+hits+" / "+count);progress(f,100*hits/count);gap(f,7);
        }}
        add(f,txt("Langkah berikutnya",16,MINT,true));notice(f,s.next(days));button(f,"Rencanakan besok",true,()->{activeDialog.dismiss();journalDay=today;journalEditor("Langkah besok: "+s.next(days));});
        openDialog("Evaluasi • "+days+" hari",f,"Tutup",()->true,null);
    }
    void journalEditor(String prompt){
        final String key=journalDay.toString();LinearLayout f=dialogBody();String old=store.map("journal").optString(key);
        EditText e=input(f,"Jurnal • "+key,old+(prompt.isEmpty()?"":(old.isEmpty()?"":"\n\n")+prompt+"\n"),InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES,true);
        e.setMinLines(6);e.setSelection(e.length());
        button(f,"Tambah panduan refleksi",false,()->{e.append("\nHal baik hari ini:\n\nTantangan dan pelajaran:\n\nSatu langkah besok:\n");e.requestFocus();});
        openDialog("Jurnal harian",f,"Simpan",()->{if(text(e).isEmpty())throw new Exception("Isi jurnal terlebih dahulu.");Store.put(store.map("journal"),key,text(e));return store.save();},null);
    }
    void journalHistory(){
        LinearLayout f=dialogBody();EditText filter=input(f,"Cari tanggal atau isi jurnal","",InputType.TYPE_CLASS_TEXT,false);LinearLayout results=vertical();add(f,results);
        ArrayList<String> keys=new ArrayList<>();store.map("journal").keys().forEachRemaining(keys::add);Collections.sort(keys,Collections.reverseOrder());
        Runnable draw=()->{results.removeAllViews();String needle=text(filter).toLowerCase(Locale.ROOT);for(String k:keys){String value=store.map("journal").optString(k);if(value.trim().isEmpty()||!(k+" "+value).toLowerCase(Locale.ROOT).contains(needle))continue;
            button(results,k+"\n"+value.substring(0,Math.min(70,value.length())),false,()->{activeDialog.dismiss();journalDay=LocalDate.parse(k);go(3);journalDialog();});}if(results.getChildCount()==0)notice(results,"Belum ada jurnal yang cocok.");};
        button(f,"Cari",true,draw);draw.run();openDialog("Arsip jurnal",f,"Tutup",()->true,null);
    }
    void journalDialog(){journalEditor("");}
    JSONObject readiness(){
        JSONObject o=store.data.optJSONObject("readiness");if(o==null){o=new JSONObject();Store.put(store.data,"readiness",o);}return o;
    }
    void readinessDialog(){
        LinearLayout f=dialogBody();notice(f,"Gunakan ini untuk refleksi menuju 2027–2028, bukan penilaian otomatis kesiapan menikah.");CheckBox[] checks=new CheckBox[READINESS.length];JSONObject r=readiness();
        for(int j=0;j<READINESS.length;j++){CheckBox cb=new CheckBox(this);cb.setText(READINESS[j]);cb.setTextColor(WHITE);cb.setButtonTintList(ColorStateList.valueOf(MINT));cb.setChecked(r.optBoolean(""+j));checks[j]=cb;add(f,cb);gap(f,5);}
        openDialog("Persiapan rumah tangga",f,"Simpan",()->{JSONObject next=new JSONObject();for(int j=0;j<checks.length;j++)Store.put(next,""+j,checks[j].isChecked());Store.put(store.data,"readiness",next);store.save();return true;},null);
    }
    LinearLayout panel(String title,int symbol){
        LinearLayout frame=card(content),bar=row(),details=vertical();
        boolean open=expanded.equals(title);
        frame.setPadding(dp(14),dp(3),dp(14),dp(open?10:3));
        bar.setMinimumHeight(dp(48));icon(bar,symbol,open?MINT:MUTED,22);hgap(bar,13);
        weight(bar,txt(title,16,open?MINT:WHITE,true));
        icon(bar,open?LifeVisuals.UP:LifeVisuals.DOWN,MUTED,21);
        tappable(bar,CARD,14,title+(open?", tutup":", buka"),()->{
            expanded=open?"":title;render();
        });
        add(frame,bar);add(frame,details);
        if(open){
            divider(details);gap(details,10);
            ScrollView page=scrollPage;
            if(!title.equals(priorPanel)){
                frame.addOnLayoutChangeListener(new View.OnLayoutChangeListener(){
                    public void onLayoutChange(View v,int x,int y,int r,int b,int ox,int oy,int or,int ob){
                        v.removeOnLayoutChangeListener(this);
                        page.post(()->page.smoothScrollTo(0,v.getTop()-dp(10)));
                    }
                });
            }
        }else details.setVisibility(View.GONE);
        return details;
    }
    String priorPanel="";
    void smartwatch(){
        LinearLayout body=panel("Smartwatch",LifeVisuals.WATCH);
        NotificationManager nm=getSystemService(NotificationManager.class);
        boolean allowed=nm.areNotificationsEnabled();
        boolean habits=Reminders.canPost(this,Reminders.CHANNEL);
        boolean meal=Reminders.canPost(this,FinanceInbox.CHANNEL);
        add(body,txt("Notifikasi di HP",15,WHITE,true));gap(body,6);
        notice(body,"Rutinitas "+(habits?"aktif":"diblokir")+"   ·   Makan "+(meal?"aktif":"diblokir"));
        notice(body,"Status ini menunjukkan izin di HP. Koneksi jam dikelola oleh aplikasi pendamping.");
        gap(body,6);add(body,txt("Teruskan ke jam",15,WHITE,true));gap(body,6);
        notice(body,"1. Pasangkan jam lewat aplikasi pendampingnya di HP.");
        notice(body,"2. Di aplikasi pendamping, buka notifikasi aplikasi dan aktifkan Bagus Life OS.");
        notice(body,"3. Pakai jam dan kirim uji. Jika jam hanya menerima saat HP terkunci, aktifkan opsi untuk tetap menerima saat HP digunakan.");
        notice(body,"Jam yang mendukung aksi bisa menandai rutinitas selesai atau menundanya 10 menit. Jam lain mungkin hanya menampilkan teks. Judul rutinitas dapat terlihat di jam.");
        if(!allowed&&Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)
            button(body,"Berikan izin notifikasi",true,this::requestNotifications);
        button(body,"Uji notifikasi ke jam",true,this::testNotification);
        notice(body,"Jika belum masuk, periksa koneksi, mode Jangan Ganggu, izin notifikasi dan penghemat baterai.");
        button(body,"Izin Android",false,this::openNotificationSettings);
        button(body,"Jadwal rutin",false,()->openSettings("Pengingat rutin"));
    }
    void paymentSettings(){
        LinearLayout c=panel("Deteksi notifikasi transaksi",LifeVisuals.WALLET);
        if(c.getVisibility()==View.GONE)return;
        boolean active=FinanceInbox.capture(this),allowed=FinanceInbox.listenerAllowed(this);
        boolean alerts=Reminders.canPost(this,FinanceInbox.CHANNEL);
        add(c,txt(PaymentNotificationListener.status(this),16,WHITE,true));gap(c,5);
        notice(c,FinanceInbox.enabledCount(this)+" aplikasi dipilih  ·  Pemberitahuan usulan "+(alerts?"aktif":"mati"));
        notice(c,"Notifikasi pembayaran yang dikenali masuk ke Uang → Usulan transaksi. Saldo berubah setelah kamu menyimpan.");
        if(!allowed){
            add(c,txt("Akses baca notifikasi belum diizinkan",15,WHITE,true));gap(c,5);
            notice(c,"Jika Android menampilkan “App was denied access”, buka Info aplikasi → ⋮ → Izinkan setelan terbatas bila tersedia. Lalu kembali dan izinkan akses notifikasi.");
            notice(c,"Akses ini luas dan dapat membuka informasi pribadi. Lanjutkan hanya jika kamu memercayai aplikasi. Catat manual atau tempel transaksi tetap bisa tanpa izin.");
            button(c,"Tempel catatan",false,this::importDialog);
            button(c,"Info aplikasi",false,()->{
                try{startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName())));}
                catch(Exception e){show("Buka Setelan → Aplikasi → Bagus Life OS.");}
            });
            button(c,"Panduan Android",false,()->{
                try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://support.google.com/android/answer/12623953?hl=id")));}
                catch(Exception e){show("Gunakan tautan bantuan di peringatan Android.");}
            });
        }
        if(!active||!allowed){
            button(c,active?"Buka akses":"Aktifkan deteksi",true,()->confirm("Izinkan deteksi pembayaran?",
                "Android memberikan akses luas ke notifikasi. Life OS menyaring aplikasi yang kamu pilih di HP dan menyimpan usulan tanpa teks asli. Lanjutkan jika setuju.",
                ()->{
                    FinanceInbox.setCapture(this,true);
                    if(FinanceInbox.listenerAllowed(this)){PaymentNotificationListener.reconnect(this);render();}else openListener();
                }));
        }else{
            button(c,PaymentNotificationListener.linked()?"Periksa notif aktif":"Sambungkan & periksa",true,()->PaymentNotificationListener.scan(this));
            notice(c,"Periksa ulang notifikasi aplikasi terpilih yang masih tampil dari 24 jam terakhir. Tidak mengubah saldo.");
            String diagnostic=PaymentNotificationListener.diagnostic();
            if(!diagnostic.isEmpty()){add(c,txt(diagnostic,14,MINT,true));gap(c,8);}
            if(FinanceInbox.drafts(this).length()>0)button(c,"Tinjau usulan",false,this::inboxDialog);
            if(alerts)button(c,"Uji deteksi",true,()->PaymentNotificationListener.test(this));
            else button(c,"Izinkan notifikasi",true,()->{
                if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)requestNotifications();
                else openNotificationSettings();
            });
            button(c,"Akses Android",false,this::openListener);
            notice(c,"Uji hanya mengecek koneksi Life OS. Tanpa notifikasi dari sumber, bagikan bukti ke Life OS atau buka Uang → Transfer.");
            String status=PaymentNotificationListener.lastProbe();
            if(!status.isEmpty()){add(c,txt(status,14,WHITE,true));gap(c,8);}
        }
        button(c,"Pilih aplikasi",false,this::sourcesDialog);
        button(c,"+ Sumber",false,this::addSourceDialog);
        if(active)button(c,"Matikan deteksi",false,()->{
            FinanceInbox.setCapture(this,false);PaymentNotificationListener.clearDiagnostic();render();show("Deteksi mati. Izin sistem dapat dicabut di akses notifikasi Android.");
        });
        if(!active&&allowed)button(c,"Akses Android",false,this::openListener);
    }
    void openListener(){
        try{startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));}
        catch(Exception e){show("Buka Pengaturan Android → Akses notifikasi.");}
    }
    void settings(){
        smartwatch();
        LinearLayout ic=panel("Inspirasi harian",LifeVisuals.SPARK);button(ic,"Pilih minat",false,()->interestDialog());
        CheckBox cb=new CheckBox(this);cb.setText("Perbarui katalog harian via GitHub");cb.setTextColor(WHITE);cb.setChecked(Inspiration.prefs(this).getBoolean("auto",true));cb.setOnCheckedChangeListener((v,on)->Inspiration.prefs(this).edit().putBoolean("auto",on).apply());add(ic,cb);
        notice(ic,"Minat dipilih di HP. Sinkronisasi terakhir: "+Inspiration.prefs(this).getString("date","koleksi bawaan"));button(ic,"Perbarui katalog",false,()->Inspiration.sync(this,true));
        LinearLayout c=panel("Pembaruan aplikasi",LifeVisuals.DOWN);
        notice(c,"Versi terpasang "+UpdateClient.installed(this)+" · "+UpdateLogic.REPO);
        button(c,"Cek pembaruan sekarang",true,()->checkUpdate(true));
        if(UpdateClient.readyFile(this).isFile())button(c,"Pasang APK yang sudah diunduh",true,()->installUpdate());
        CheckBox automatic=new CheckBox(this);automatic.setText("Cek otomatis setiap hari");automatic.setTextColor(WHITE);automatic.setButtonTintList(ColorStateList.valueOf(MINT));automatic.setChecked(UpdateClient.auto(this));add(c,automatic);
        automatic.setOnCheckedChangeListener((v,on)->{UpdateClient.setAuto(this,on);if(on){requestNotifications();startupUpdateCheck();}});
        notice(c,"Notifikasi jika rilis baru tersedia. Unduh dan pemasangan tetap perlu persetujuanmu. Jadwal mengikuti Android dan jaringan.");
        notice(c,"Repository publik: tidak perlu akun atau token GitHub. Data dan transaksi tidak dikirim ke GitHub.");
        if(UpdateClient.hasToken(this))button(c,"Hapus token GitHub lama (tidak diperlukan)",false,()->clearUpdateToken());
        c=panel("Profil pribadi",LifeVisuals.HOME);notice(c,"Pemilik: "+store.data.optString("name"));button(c,"Edit nama",false,()->{LinearLayout f=dialogBody();EditText name=input(f,"Nama",store.data.optString("name"),InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_CAP_WORDS,false);openDialog("Edit nama",f,"Simpan",()->{if(text(name).isEmpty())throw new Exception("Nama wajib diisi.");Store.put(store.data,"name",text(name));store.save();return true;},null);});
        c=panel("Pengingat rutin",LifeVisuals.ROUTINE);boolean permitted=Reminders.canPost(this,Reminders.CHANNEL);notice(c,permitted?"Izin notifikasi aktif.":"Izin notifikasi belum aktif.");
        AlarmManager am=getSystemService(AlarmManager.class);boolean exact=Build.VERSION.SDK_INT<31||am.canScheduleExactAlarms();notice(c,exact?"Izin alarm presisi tersedia.":"Alarm presisi belum diizinkan. Pengingat dapat terlambat karena sistem dan penghemat baterai.");
        int enabled=0;JSONArray hs=store.arr("habits");for(int i=0;i<hs.length();i++)if(hs.optJSONObject(i).optBoolean("notify"))enabled++;notice(c,enabled+" dari "+hs.length()+" rutinitas menggunakan pengingat.");
        button(c,"Aktifkan semua",true,()->confirm("Aktifkan pengingat?","Semua rutinitas yang ada akan mengirim notifikasi pada hari dan waktu yang dipilih.",()->{for(int i=0;i<hs.length();i++)Store.put(hs.optJSONObject(i),"notify",true);store.save();Reminders.scheduleAll(this,store);requestNotifications();render();}));
        button(c,"Izin notifikasi",false,()->{if(!permitted&&Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)requestNotifications();else openNotificationSettings();});
        if(Build.VERSION.SDK_INT>=31&&!exact)button(c,"Izinkan alarm presisi",false,()->{try{startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,Uri.parse("package:"+getPackageName())));}catch(Exception e){show("Buka izin Alarm & pengingat di Pengaturan Android.");}});
        button(c,"Uji notifikasi",false,()->testNotification());button(c,"Matikan semua",false,()->{for(int i=0;i<hs.length();i++)Store.put(hs.optJSONObject(i),"notify",false);store.save();Reminders.scheduleAll(this,store);FocusService.disable(this);render();});
        overlaySettings(c);
        paymentSettings();
        c=panel("Pengingat pengeluaran makan",LifeVisuals.PLUS);notice(c,"Makan siang "+MealReminders.time(this,0)+" · Makan malam "+MealReminders.time(this,1)+" · hanya jika belum dicatat / belum ditandai tanpa biaya.");button(c,"Atur pengingat makan",false,()->mealSettings());
        c=panel("Keuangan & pernikahan",LifeVisuals.WALLET);notice(c,"Saldo awal "+Logic.money(store.data.optLong("opening"))+" · Target nikah "+store.data.optString("weddingDate"));button(c,"Saldo awal",false,()->openingDialog());button(c,"Target keuangan",false,()->goalDialog());button(c,"Kesiapan menikah",false,()->readinessDialog());
        c=panel("Aset & harga",LifeVisuals.COIN);notice(c,"Harga online "+(PriceStore.online(this)?"aktif":"mati")+" · Pengingat ringkasan "+(AssetReminder.every(this).equals("off")?"mati":"aktif")+".");button(c,"Atur harga",false,()->openAssets(AssetScreen.WATCH));button(c,"Atur pengingat",false,()->openAssets(AssetScreen.SUMMARY));
        c=panel("Jadwal tidur",LifeVisuals.MOON);notice(c,store.data.optString("bed")+" → "+store.data.optString("wake"));button(c,"Ubah jadwal",false,()->sleepGoals());
        c=panel("Data & privasi",LifeVisuals.SETTINGS);notice(c,"Data pribadi tetap disimpan di perangkat. Internet untuk pembaruan aplikasi dan katalog inspirasi melalui GitHub, serta harga aset jika kamu mengaktifkannya. Cadangan JSON tidak terenkripsi; simpan pribadi. Termasuk keuangan, aset, tujuan, riwayat harga, rutinitas, jurnal, tidur, usulan transaksi dan pengaturan makan.");String last=getSharedPreferences("backup_meta",0).getString("lastExport","");if(!last.isEmpty())notice(c,"Backup terakhir: "+last);button(c,"Unduh backup",true,this::backup);button(c,"Impor",false,this::restore);if(BackupStore.hasCheckpoint(this))button(c,"Pulihkan data sebelum impor terakhir",false,()->undoImport());
        priorPanel=expanded;
        notice(content,"Bagus Life OS • versi "+UpdateClient.installed(this)+" · Android 8 ke atas");
    }
    void startupUpdateCheck(){
        if(!UpdateClient.auto(this)||updateBusy)return;
        long now=System.currentTimeMillis(),last=UpdateClient.prefs(this).getLong("last_check",0);
        if(now>=last&&now-last<86400000L)return;
        UpdateClient.prefs(this).edit().putLong("last_check",now).apply();
        checkUpdate(false);
    }
    boolean liveUpdateUi(){return !isFinishing()&&!isDestroyed();}
    void updateTokenDialog(){
        LinearLayout f=dialogBody();
        notice(f,"Repo tetap private. Buat fine-grained personal access token khusus repo "+UpdateLogic.REPO+" dengan Contents: Read-only, masa berlaku terbatas. Jangan gunakan token admin atau bagikan token di chat.");
        EditText token=input(f,"Token GitHub (opsional untuk repo publik)","",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD,false);
        token.setSaveEnabled(false);
        if(Build.VERSION.SDK_INT>=26)token.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
        notice(f,"Token hanya disimpan terenkripsi melalui Android Keystore, tidak masuk cadangan data. Token hanya dikirim ke API GitHub repo ini.");
        button(f,"Buka pengaturan token di GitHub",false,()->{try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://github.com/settings/personal-access-tokens/new")));}catch(Exception e){show("Buka GitHub di browser.");}});
        openDialog("Akses pembaruan",f,"Simpan token",()->{if(text(token).isEmpty())throw new Exception("Isi token baru atau gunakan tombol hapus token.");UpdateClient.setToken(this,text(token));token.setText("");return true;},null);
    }
    void clearUpdateToken(){
        confirm("Hapus token GitHub?","Akses ke repo private akan berhenti sampai token baru disimpan.",()->{try{UpdateClient.setToken(this,"");render();show("Token dihapus dari perangkat.");}catch(Exception e){show("Gagal menghapus token.");}});
    }
    void checkUpdate(boolean manual){
        if(updateBusy){if(manual)show("Pengecekan atau unduhan sedang berlangsung.");return;}
        updateBusy=true;
        if(manual)show("Memeriksa rilis terbaru di GitHub…");
        new Thread(()->{
            UpdateLogic.Release r=null;String failure=null;
            try{r=UpdateClient.check(this);UpdateClient.prefs(this).edit().putLong("last_check",System.currentTimeMillis()).apply();}catch(Exception e){failure=e.getMessage()==null?"Pembaruan tidak tersedia.":e.getMessage();}
            final UpdateLogic.Release release=r;final String problem=failure;
            if(!manual&&release!=null)UpdateClient.notifyAvailable(this,release);
            runOnUiThread(()->{updateBusy=false;if(!liveUpdateUi()||!manual)return;
                if(problem!=null){new AlertDialog.Builder(this).setTitle("Belum dapat memeriksa update").setMessage(problem).setPositiveButton("Tutup",null).show();return;}
                if(release==null){new AlertDialog.Builder(this).setTitle("Sudah versi terbaru").setMessage("Tidak ada rilis stabil yang lebih baru dari "+UpdateClient.installed(this)+".").setPositiveButton("Tutup",null).show();return;}
                String msg="Versi "+release.version+" tersedia. Ukuran "+String.format(java.util.Locale.US,"%.2f MB",release.size/1048576.0)+"\n\n"+release.notes;
                new AlertDialog.Builder(this).setTitle("Pembaruan tersedia").setMessage(msg).setNegativeButton("Nanti",null).setPositiveButton("Unduh dan pasang",(d,w)->downloadUpdate(release)).show();
            });
        },"lifeos-update-check").start();
    }
    void downloadUpdate(UpdateLogic.Release release){
        if(updateBusy){show("Pembaruan sedang berjalan.");return;}updateBusy=true;
        ProgressDialog progress=new ProgressDialog(this);progress.setTitle("Mengunduh Bagus Life OS "+release.version);progress.setMessage("Memverifikasi APK sebelum pemasangan");progress.setProgressStyle(ProgressDialog.STYLE_HORIZONTAL);progress.setMax(100);progress.setCancelable(false);progress.show();
        new Thread(()->{
            String failure=null;
            try{UpdateClient.download(this,release,p->runOnUiThread(()->{if(liveUpdateUi())progress.setProgress(p);}));}catch(Exception e){failure=e.getMessage()==null?"Unduhan gagal.":e.getMessage();}
            final String problem=failure;
            runOnUiThread(()->{updateBusy=false;if(!liveUpdateUi())return;progress.dismiss();render();
                if(problem!=null){new AlertDialog.Builder(this).setTitle("Unduhan ditolak / gagal").setMessage(problem).setPositiveButton("Tutup",null).show();return;}
                installUpdate();
            });
        },"lifeos-update-download").start();
    }
    void installUpdate(){
        try{
            if(!getPackageManager().canRequestPackageInstalls()){
                new AlertDialog.Builder(this).setTitle("Izinkan instalasi pembaruan").setMessage("Aktifkan Izinkan dari sumber ini untuk Bagus Life OS. Setelah kembali, tekan Pasang APK yang sudah diunduh. Android tetap meminta persetujuan instalasi.").setNegativeButton("Nanti",null).setPositiveButton("Buka izin",(d,w)->{try{UpdateClient.install(this);}catch(Exception e){show("Izin pemasangan tidak tersedia.");}}).show();
            }else UpdateClient.install(this);
        }catch(Exception e){show(e.getMessage()==null?"Pemasangan tidak tersedia.":e.getMessage());}
    }
    boolean pendingOverlay;
    void resumeOverlay(){
        boolean granted=Settings.canDrawOverlays(this);
        if(pendingOverlay){
            pendingOverlay=false;
            if(granted)FocusService.enable(this);
            else show("Izin belum diberikan. Notifikasi biasa tetap tersedia.");
        }else if(FocusService.enabled(this)){
            if(!granted)FocusService.disable(this);
            else if(!FocusService.running())FocusService.enable(this);
        }
    }
    void overlaySettings(LinearLayout parent){
        gap(parent,10);divider(parent);gap(parent,12);
        boolean on=FocusService.enabled(this)&&Settings.canDrawOverlays(this);
        LinearLayout line=row();weight(line,txt("Pop-up saat buka HP",16,WHITE,true));
        line.addView(txt(on?"Aktif":"Nonaktif",13,on?MINT:MUTED,true));add(parent,line);gap(parent,6);
        notice(parent,"Satu rutinitas yang sudah waktunya muncul saat HP dibuka atau jadwal tiba. Jeda 10 menit atau konfirmasi Selesai.");
        boolean hasRoutine=false;JSONArray habits=store.arr("habits");
        for(int j=0;j<habits.length();j++)if(habits.optJSONObject(j).optBoolean("notify")){hasRoutine=true;break;}
        if(!hasRoutine)notice(parent,"Belum ada pengingat aktif. Buka Rutin → Edit untuk memilih rutinitas yang ingin diingatkan.");
        if(on)notice(parent,"Matikan kapan saja di sini atau dari notifikasi status. Android dapat menyembunyikan kartu pada layar tertentu.");
        button(parent,on?"Matikan pop-up":"Aktifkan pop-up",!on,()->{
            if(on){FocusService.disable(this);render();return;}
            confirm("Tampilkan pengingat di atas aplikasi lain?",
                "Kartu akan menutupi aplikasi yang sedang kamu gunakan sampai dijeda atau diselesaikan. Life OS menggunakan layanan dengan notifikasi status dan tidak membaca isi layar. Pilih Bagus Life OS di setelan Android, izinkan tampil di atas aplikasi lain, lalu kembali.",
                ()->{
                    if(Settings.canDrawOverlays(this)){FocusService.enable(this);render();return;}
                    pendingOverlay=true;
                    try{startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+getPackageName())));}
                    catch(RuntimeException e){
                        try{startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION));}
                        catch(RuntimeException unsupported){pendingOverlay=false;show("Pengaturan pop-up tidak tersedia di HP ini.");}
                    }
                });
        });
        button(parent,"Uji pop-up",false,()->{
            JSONObject sample=Store.obj("title","Rapikan tempat tidur","category","Kebersihan","time",LocalTime.now().format(Logic.CLOCK));
            new ReminderCard(this,sample,true,()->show("Simulasi dijeda"),()->show("Simulasi selesai")).show();
        });
    }
    void openNotificationSettings(){try{startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,getPackageName()));}catch(Exception e){show("Buka Pengaturan Android > Aplikasi > Notifikasi.");}}
    void requestNotifications(){if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},22);}
    @Override public void onRequestPermissionsResult(int req,String[] perms,int[] results){super.onRequestPermissionsResult(req,perms,results);if(req==22){show(results.length>0&&results[0]==PackageManager.PERMISSION_GRANTED?"Notifikasi diizinkan":"Notifikasi belum diizinkan. Buka pengaturan Android jika perlu.");render();}}
    void testNotification(){
        if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED){
            requestNotifications();return;
        }
        if(!Reminders.canPost(this,Reminders.CHANNEL)){
            show("Aktifkan notifikasi Rutinitas harian, lalu ulangi uji.");openNotificationSettings();return;
        }
        Reminders.test(this);show("Uji dikirim dari HP. Periksa jam.");
    }
    void openingDialog(){LinearLayout f=dialogBody();notice(f,"Isi saldo sebelum transaksi pertama, per sumber. Saldo lama masuk ke Belum ditentukan. Pindahkan angka lama ke rekening/cash yang benar dan set Belum ditentukan ke 0 agar tidak dihitung ganda.");JSONObject w=FinanceLogic.openings(store.data);List<String> keys=Catalog.ids(store.data,"account",true);
        keys.removeIf(k->Catalog.hidden(store.data,"account",k)&&w.optLong(k)==0);
        EditText[] es=new EditText[keys.size()];
        for(int j=0;j<es.length;j++){String account=keys.get(j);es[j]=input(f,labelOf("account",account),String.valueOf(w.optLong(account,0)),InputType.TYPE_CLASS_NUMBER,false);}
        openDialog("Saldo awal per sumber",f,"Simpan",()->{JSONObject next=new JSONObject();for(int j=0;j<es.length;j++)Store.put(next,keys.get(j),amount(es[j],true));if(FinanceLogic.openingTotal(next)>100000000000000L)throw new Exception("Total saldo awal terlalu besar.");
            store.reload();Store.put(store.data,"walletOpening",next);Store.put(store.data,"opening",FinanceLogic.openingTotal(next));saveChoices();return true;},null);
    }
    void sourcesDialog(){
        Sheet sheet=new Sheet("Aplikasi terpilih");
        notice(sheet.body,"Centang sumber dan pilih dompet. Ketuk roda gigi untuk memeriksa notifikasi transaksi di Android.");
        JSONArray src=FinanceInbox.sources(this);
        List<String> keys=Catalog.ids(store.data,"account",false);
        keys.remove(FinanceLogic.UNKNOWN);keys.add(0,FinanceLogic.UNKNOWN);
        String[] labels=new String[keys.size()];
        for(int i=0;i<keys.size();i++)labels[i]=labelOf("account",keys.get(i));
        LinearLayout list=tile(sheet.body);
        for(int i=0;i<src.length();i++){
            if(i>0)divider(list);
            JSONObject source=src.optJSONObject(i);String app=source.optString("label");
            LinearLayout line=row();
            CheckBox cb=new CheckBox(this);cb.setText(app);cb.setTextColor(WHITE);
            cb.setTextSize(14);cb.setMinimumHeight(dp(48));cb.setChecked(source.optBoolean("enabled"));
            cb.setOnCheckedChangeListener((v,on)->Store.put(source,"enabled",on));weight(line,cb);
            String current=source.optString("account");
            if(!keys.contains(current)){current=FinanceLogic.UNKNOWN;Store.put(source,"account",current);}
            TextView wallet=txt(labelOf("account",current)+"  ▾",13,MINT,true);
            wallet.setGravity(Gravity.CENTER_VERTICAL|Gravity.END);wallet.setMinimumHeight(dp(48));
            wallet.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("Dompet untuk "+app)
                .setItems(labels,(d,index)->{
                    Store.put(source,"account",keys.get(index));wallet.setText(labels[index]+"  ▾");
                }).show());
            weight(line,wallet);
            line.addView(iconButton(LifeVisuals.SETTINGS,"Notifikasi "+app,()->{
                try{startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE,source.optString("package")));}
                catch(Exception ex){show("Buka Setelan HP → Aplikasi → "+app+" → Notifikasi.");}
            }));
            add(list,line);
        }
        sheet.submit("Simpan pilihan",()->{FinanceInbox.saveSources(this,src);return true;},null);
    }
    void addSourceDialog(){
        LinearLayout f=dialogBody();notice(f,"Untuk bank atau e-wallet lain. Ambil ID aplikasi dari tautan Google Play (bagian id=); pilih sumber uang. Jangan masukkan aplikasi non-keuangan.");
        EditText label=input(f,"Nama aplikasi","",InputType.TYPE_CLASS_TEXT,false);EditText pkg=input(f,"ID paket aplikasi","",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_URI,false);List<String> keys=Catalog.ids(store.data,"account",false);keys.remove(FinanceLogic.UNKNOWN);keys.add(0,FinanceLogic.UNKNOWN);
        String[] labels=new String[keys.size()];for(int i=0;i<labels.length;i++)labels[i]=labelOf("account",keys.get(i));
        Spinner method=spinner(f,"Dompet default",labels,0);
        openDialog("Tambahkan sumber",f,"Simpan",()->{String id=text(pkg),name=text(label);if(!id.matches("[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z][a-zA-Z0-9_]*){1,8}")||name.isEmpty()||name.length()>40||id.equals(getPackageName()))throw new Exception("ID paket/nama aplikasi tidak valid.");JSONArray src=FinanceInbox.sources(this);for(int i=0;i<src.length();i++)if(id.equals(src.optJSONObject(i).optString("package")))throw new Exception("Aplikasi sudah ada.");if(src.length()>=30)throw new Exception("Maksimal 30 sumber.");src.put(Store.obj("package",id,"label",name,"account",keys.get(method.getSelectedItemPosition()),"enabled",true));FinanceInbox.saveSources(this,src);return true;},null);
    }
    void mealSettings(){
        LinearLayout f=dialogBody();CheckBox[] on=new CheckBox[2];Button[] time=new Button[2];
        for(int i=0;i<2;i++){on[i]=new CheckBox(this);on[i].setText("Aktifkan "+MealReminders.NAMES[i]);on[i].setTextColor(WHITE);on[i].setChecked(MealReminders.enabled(this,i));add(f,on[i]);time[i]=clock(f,"Jam pengingat",MealReminders.time(this,i));}
        notice(f,"Pengingat tidak dikirim jika jenis makan yang sesuai sudah dicatat atau ditandai tanpa biaya. Alarm presisi dan izin notifikasi memengaruhi ketepatan waktu.");
        openDialog("Jadwal makan",f,"Simpan",()->{for(int i=0;i<2;i++)MealReminders.set(this,i,on[i].isChecked(),time[i].getText().toString());MealReminders.scheduleAll(this);requestNotifications();return true;},null);
    }
    void goalDialog(){LinearLayout f=dialogBody();EditText target=input(f,"Target dana pernikahan (Rp)",Long.toString(store.data.optLong("weddingTarget")),InputType.TYPE_CLASS_NUMBER,false);Button d=calendar(f,"Tanggal target (fleksibel)",store.data.optString("weddingDate"));EditText g=input(f,"Target pemasukan bulanan (Rp)",Long.toString(store.data.optLong("incomeGoal")),InputType.TYPE_CLASS_NUMBER,false);notice(f,"Isi 0 bila belum punya target nominal. Target tidak mengubah saldo.");
        openDialog("Target pribadi",f,"Simpan",()->{long a=amount(target,true),b=amount(g,true);Store.put(store.data,"weddingTarget",a);Store.put(store.data,"weddingDate",d.getText().toString());Store.put(store.data,"incomeGoal",b);store.save();return true;},null);}
    void sleepGoals(){LinearLayout f=dialogBody();Button b=clock(f,"Target waktu tidur",store.data.optString("bed")),w=clock(f,"Target waktu bangun",store.data.optString("wake"));notice(f,"Target ini juga memperbarui rutinitas bawaan bangun dan bersiap tidur, jika belum diganti namanya.");
        openDialog("Target tidur",f,"Simpan",()->{Store.put(store.data,"bed",b.getText().toString());Store.put(store.data,"wake",w.getText().toString());JSONArray hs=store.arr("habits");for(int j=0;j<hs.length();j++){JSONObject h=hs.optJSONObject(j);String name=h.optString("title");if(name.equals("Bangun & minum air"))Store.put(h,"time",w.getText().toString());else if(name.equals("Kurangi layar & bersiap tidur"))Store.put(h,"time",LocalTime.parse(b.getText()).minusMinutes(30).format(Logic.CLOCK));}store.save();Reminders.scheduleAll(this,store);return true;},null);}
    void backup(){confirm("Unduh backup data?","File JSON memuat catatan pribadi, termasuk uang dan jurnal. Simpan di folder pribadi atau lokasi yang kamu pilih. Jangan unggah ke repository publik. Backup ini tidak terenkripsi.",()->{Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/json").putExtra(Intent.EXTRA_TITLE,"Bagus-LifeOS-Backup-"+LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmmss"))+".json");startActivityForResult(i,90);});}
    void restore(){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");startActivityForResult(i,91);}
    void previewRestore(BackupLogic.Data data){
        new AlertDialog.Builder(this).setTitle("Pratinjau impor backup").setMessage(data.summary()+"\n\nData saat ini akan diganti, bukan digabung. Salinan pemulihan sebelum impor dibuat di perangkat. Untuk impor penuh, akses deteksi transaksi perlu diaktifkan lagi.").setNegativeButton("Batal",null).setPositiveButton("Pulihkan",(d,w)->applyBackup(data)).show();
    }
    void applyBackup(BackupLogic.Data data){try{BackupStore.apply(this,store,data);habitDay=LocalDate.now();journalDay=LocalDate.now();render();show("Data berhasil dipulihkan.");}catch(Exception e){store.reload();render();show(e.getMessage()==null?"Impor gagal.":e.getMessage());}}
    void undoImport(){try{previewRestore(BackupStore.readCheckpoint(this));}catch(Exception e){show("Cadangan pemulihan tidak dapat dibaca.");}}
    @Override protected void onActivityResult(int req,int result,Intent i){
        super.onActivityResult(req,result,i);if(result!=RESULT_OK||i==null||i.getData()==null)return;Uri u=i.getData();
        if(req==90){try{byte[] bytes=BackupStore.bytes(BackupStore.snapshot(this,store));try(OutputStream out=getContentResolver().openOutputStream(u,"wt")){if(out==null)throw new IOException();out.write(bytes);out.flush();}getSharedPreferences("backup_meta",0).edit().putString("lastExport",LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd MMM yyyy HH:mm",new Locale("id","ID")))).apply();render();show("Backup data disimpan.");}catch(Exception e){show("Ekspor gagal. Coba lokasi lain.");}}
        if(req==91){try(InputStream in=getContentResolver().openInputStream(u)){previewRestore(BackupStore.read(in));}catch(Exception e){new AlertDialog.Builder(this).setTitle("Backup tidak valid").setMessage("Data lama tidak diubah. "+(e.getMessage()==null?"File tidak dapat dibaca.":e.getMessage())).setPositiveButton("Tutup",null).show();}}
    }
}
