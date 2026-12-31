package io.github.jsonderulo.nokianative;

import android.app.Activity;
import android.content.Intent;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.nio.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.zip.*;

public final class Player extends Activity {
    LinearLayout root;
    File dir;
    TextView status;
    EditText prompt;
    volatile Process child;
    String profile="N900";
    boolean busy;
    volatile int generation;
    ScrollView scroll;
    static final int BLUE=0xff9dcaff, BG=0xff101626;

    int dp(int n){return Math.round(getResources().getDisplayMetrics().density*n);}
    TextView label(String text,int size,int color){
        TextView v=new TextView(this);
        v.setText(text);
        v.setTextSize(size);
        v.setTextColor(color);
        v.setGravity(Gravity.CENTER);
        return v;
    }
    TextView button(String title,Runnable click){
        TextView t=label(title,16,Color.WHITE);
        GradientDrawable bg=new GradientDrawable();
        bg.setCornerRadius(dp(16));
        bg.setColor(0xff253858);
        t.setBackground(bg);
        t.setOnClickListener(v->click.run());
        t.setOnTouchListener((v,e)->{bg.setColor(e.getAction()==0?0xff437dc1:0xff253858);return false;});
        return t;
    }
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        dir=new File(getFilesDir(),"runtime");
        root=new LinearLayout(this);
        root.setBackgroundColor(BG);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setOnApplyWindowInsetsListener((v,i)->{
            v.setPadding(dp(10)+i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),
                dp(10)+i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());return i;});
        setContentView(root);
        menu("");
    }
    void stop(){
        generation++;
        if(child!=null)child.destroyForcibly();
        child=null;
        busy=false;
        root.setKeepScreenOn(false);
    }
    void menu(String message){
        stop();
        busy=false;
        root.removeAllViews();
        root.addView(label("NokiaNative",32,Color.WHITE),-1,dp(55));
        root.addView(label("MAEMO  5     /     MEEGO  1.2",14,BLUE),-1,dp(44));
        boolean ready=dir.isDirectory();
        root.addView(button(ready?"Start console":"Import NokiaNative.zip",()->{
            if(ready)start();
            else startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                .setType("*/*").addCategory(Intent.CATEGORY_OPENABLE),1);
        }),Math.min(dp(310),getResources().getDisplayMetrics().widthPixels-dp(48)),dp(56));
        status=label(message.isEmpty()?(ready?"Native ARM32  ·  Console preview":"Use pack.py with your N900 and N9 firmware files."):message,14,0xffbac9e3);
        status.setPadding(dp(12),dp(14),dp(12),0);
        root.addView(status,-1,-2);
    }
    @Override protected void onActivityResult(int req,int result,Intent data){
        super.onActivityResult(req,result,data);
        if(result!=RESULT_OK||data==null||data.getData()==null||busy)return;
        busy=true;
        root.removeAllViews();
        root.setKeepScreenOn(true);
        root.addView(label("Verifying console…",20,BLUE),-1,-1);
        new Thread(()->{
            try{
                install(data.getData());
                runOnUiThread(()->{if(!isDestroyed()){busy=false;start();}});
            }catch(Exception e){runOnUiThread(()->{if(!isDestroyed())menu("Import failed. "+e);});}
        }).start();
    }
    void install(Uri uri)throws Exception{
        File stage=new File(getFilesDir(),"pending");
        byte[] buf=new byte[65536];
        long total=0;
        try(ZipInputStream z=new ZipInputStream(new BufferedInputStream(getContentResolver().openInputStream(uri)));
            BufferedReader list=new BufferedReader(new InputStreamReader(getAssets().open("checksums")))){
            String line;
            while((line=list.readLine())!=null){
                String name=line.substring(65);
                ZipEntry entry=z.getNextEntry();
                if(entry==null||!name.equals(entry.getName()))throw new IOException("Choose the ZIP created by pack.py");
                File file=new File(stage,name);
                file.getParentFile().mkdirs();
                MessageDigest hash=MessageDigest.getInstance("SHA-256");
                try(OutputStream out=new FileOutputStream(file)){
                    int n;
                    while((n=z.read(buf))!=-1){
                        if(isDestroyed()||(total+=n)>45000000L)throw new IOException("Interrupted or oversized import");
                        hash.update(buf,0,n);
                        out.write(buf,0,n);
                    }
                }
                StringBuilder hex=new StringBuilder();
                for(byte v:hash.digest())hex.append(String.format(Locale.ROOT,"%02x",v&255));
                if(!line.startsWith(hex.toString()))throw new IOException("Unexpected version of "+name);
                if(name.endsWith("ld-linux.so.3")&&!file.setExecutable(true,true))throw new IOException("Loader permissions failed");
            }
            if(z.getNextEntry()!=null||!stage.renameTo(dir))throw new IOException("Could not finish setup");
        }
    }

    void start(){
        stop();
        root.removeAllViews();
        LinearLayout tabs=new LinearLayout(this);
        root.addView(tabs,-1,dp(50));
        for(String name:new String[]{"N900","N9"}){
            TextView tab=button(name.equals("N900")?"N900   /   Maemo 5":"N9   /   Harmattan",()->{
                if(!name.equals(profile)){profile=name;start();}
            });
            tab.setTextColor(name.equals(profile)?0xff81f6ce:0xffb2bfd0);
            tabs.addView(tab,cell());
        }
        scroll=new ScrollView(this);
        root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        status=label("",14,Color.WHITE);
        status.setTypeface(Typeface.MONOSPACE);
        status.setTextIsSelectable(true);
        status.setGravity(Gravity.START);
        status.setPadding(dp(8),dp(10),dp(8),dp(16));
        scroll.addView(status);
        LinearLayout actions=new LinearLayout(this);
        root.addView(actions,-1,dp(48));
        actions.addView(button("System",()->execute("system")),cell());
        actions.addView(button("Packages",()->execute("packages")),cell());
        actions.addView(button("Perl",()->execute("perl -v")),cell());
        actions.addView(button("Clear",()->status.setText("")),cell());
        LinearLayout bar=new LinearLayout(this);
        root.addView(bar,-1,dp(56));
        prompt=new EditText(this);
        prompt.setSingleLine(true);
        prompt.setHint("BusyBox command");
        prompt.setTypeface(Typeface.MONOSPACE);
        prompt.setTextSize(15);
        prompt.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_GO);
        prompt.setOnEditorActionListener((v,a,e)->{submit();return true;});
        bar.addView(prompt,cell());
        bar.addView(button("Run",this::submit),dp(80),dp(46));
        execute("system");
    }
    LinearLayout.LayoutParams cell(){
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-1,1);
        p.setMargins(dp(2),dp(3),dp(2),dp(3));return p;
    }
    void submit(){
        if(busy)return;
        String input=prompt.getText().toString().trim();
        if(input.isEmpty())return;
        prompt.setText("");
        execute(input);
    }
    void print(String text){
        if(status.length()>60000)status.setText("");
        status.append(text);
        scroll.post(()->scroll.fullScroll(View.FOCUS_DOWN));
    }
    void execute(String command){
        if(busy)return;
        busy=true;
        int id=generation;
        String selected=profile;
        File wd=new File(dir,selected);
        print(selected+" $ "+command+"\n");
        new Thread(()->{
            String result;
            try{
                new File(wd,"var/lib/dpkg/updates").mkdirs();
                new File(wd,"var/lib/dpkg/info").mkdirs();
                String script=command;
                String prefix="run(){ ./lib/ld-linux.so.3 --library-path ./lib:./usr/lib \"$@\"; }; "+
                    "bb(){ run ./bin/busybox \"$@\"; }; "+
                    "perl(){ run ./usr/bin/perl \"$@\"; }; "+
                    "packages(){ run ./usr/bin/dpkg-query --admindir=./var/lib/dpkg -W \"$@\"; }; ";
                if(selected.equals("N900"))prefix+="calc(){ run ./usr/bin/osso_calculator_engine \"$*\"; }; ";
                if(command.equals("system"))script="bb sed 's/ [\\\\].*//' etc/issue; bb | bb head -n 1; bb uname -rm; "+
                    "echo 'Android kernel · ARM32 userland'; echo 'Try bb ls, packages, perl -v"+
                    (selected.equals("N900")?", calc 7*6":"")+"'";
                else if(command.equals("packages"))script="packages | bb grep -E '^(hildon-desktop|osso-calculator|meegotouchhome|libmeegotouch|maemo-launcher|mcompositor|harmattan)' | bb head -n 10; echo 'Firmware package count'; packages | bb wc -l";
                ProcessBuilder pb=new ProcessBuilder("./lib/ld-linux.so.3","--library-path","./lib:./usr/lib",
                    "./bin/busybox","ash","-c",prefix+script);
                pb.directory(wd).redirectErrorStream(true);
                pb.environment().clear();
                pb.environment().put("HOME",wd.getAbsolutePath());
                pb.environment().put("PATH","/nonexistent");
                pb.environment().put("LC_ALL","C");
                Process p=pb.start();
                if(id!=generation){p.destroyForcibly();return;}
                child=p;
                p.getOutputStream().close();
                java.io.ByteArrayOutputStream data=new java.io.ByteArrayOutputStream();
                Thread reader=new Thread(()->{
                    try(InputStream in=p.getInputStream()){
                        int n; byte[] block=new byte[4096];
                        while((n=in.read(block))>0){
                            if(data.size()+n>32768){p.destroyForcibly();break;}
                            data.write(block,0,n);
                        }
                    }catch(IOException ignored){}
                });
                reader.start();
                boolean done=p.waitFor(6,java.util.concurrent.TimeUnit.SECONDS);
                if(!done)p.destroyForcibly();
                reader.join(400);
                result=data.toString("UTF-8")+(!done?"Timed out":p.exitValue()==0?"":"\nExit "+p.exitValue());
            }catch(Exception e){result=e.toString();}
            String text=result;
            runOnUiThread(()->{if(id==generation){print(text+"\n");busy=false;child=null;}});
        }).start();
    }
    @Override protected void onDestroy(){stop();super.onDestroy();}
}
