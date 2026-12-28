package com.bravestudios.remote

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.drawable.GradientDrawable
import android.view.MotionEvent
import android.view.View
import android.widget.*
import dadb.Dadb
import dadb.AdbKeyPair
import java.io.File
import java.util.concurrent.Executors
import kotlin.math.abs

class MainActivity : Activity() {
 private val orange=Color.rgb(250,89,15)
 private val cream=Color.rgb(255,244,230)
 private val worker=Executors.newSingleThreadExecutor()
 private var adb:Dadb?=null
 private var widthTV=1920; private var heightTV=1080
 private lateinit var status:TextView
 private fun dp(n:Int)=(n*resources.displayMetrics.density).toInt()
 private fun bg(c:Int)=GradientDrawable().apply{setColor(c);cornerRadius=dp(16).toFloat()}
 private fun label(s:String,size:Float)=TextView(this).apply{text=s;textSize=size;setTextColor(Color.DKGRAY);setPadding(dp(8),dp(8),dp(8),dp(8))}
 private fun report(s:String)=runOnUiThread{status.text=s}
 private fun send(cmd:String){worker.execute{try{val d=adb ?: error("Connect first");val r=d.shell(cmd);if(r.exitCode!=0) report("TV rejected command: ${r.output.take(100)}")}catch(e:Exception){report(e.message?:"Connection error")}}}
 private fun key(n:Int)=send("input keyevent $n")
 override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState)
 val root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(16),dp(18),dp(16),dp(18));setBackgroundColor(cream)}
 val scroll=ScrollView(this);scroll.addView(root);setContentView(scroll)
 root.addView(label("BRAVE remote.",30f).apply{setTextColor(orange);setTypeface(null,1)})
 status=label("Not connected",14f);root.addView(status)
 val host=EditText(this).apply{setSingleLine();hint="TV IPv4 address";setText(getPreferences(0).getString("host","192.168.1.101"))};root.addView(host)
 fun button(s:String,action:()->Unit)=Button(this).apply{text=s;isAllCaps=false;setTextColor(Color.WHITE);background=bg(orange);setOnClickListener{action()}}
 root.addView(button("Connect to TV"){
 val ip=host.text.toString().trim();val parts=ip.split('.');if(parts.size!=4 || parts.any{(it.toIntOrNull() ?: -1) !in 0..255} || !(ip.startsWith("192.168.")||ip.startsWith("10.")||(parts[0]=="172" && parts[1].toInt() in 16..31))){report("Enter a private LAN IPv4 address");return@button}
 getPreferences(0).edit().putString("host",ip).apply();report("Connecting…")
 worker.execute{try{adb?.close();adb=null;val priv=File(filesDir,"adbkey");val pub=File(filesDir,"adbkey.pub");if(!priv.exists()||!pub.exists()) AdbKeyPair.generate(priv,pub);val d=Dadb.create(ip,5555,AdbKeyPair.read(priv,pub));try{val r=d.shell("wm size");check(r.exitCode==0);val m=Regex("(\\d+)x(\\d+)").findAll(r.output).lastOrNull();if(m!=null){widthTV=m.groupValues[1].toInt();heightTV=m.groupValues[2].toInt()};adb=d;report("Connected • ${widthTV} × ${heightTV}")}catch(e:Exception){d.close();throw e}}catch(e:Exception){report(e.message?:"Connection failed")}}
 })
 root.addView(label("Touch surface • tap to click, drag to scroll",14f))
 root.addView(Pad(),LinearLayout.LayoutParams(-1,dp(210)))
 val input=EditText(this).apply{hint="Type text to send";setSingleLine()};root.addView(input)
 root.addView(button("Send text") {val s=input.text.toString();if(s.isEmpty())return@button;if(!s.all{it in ' '..'~'}||s.contains("%s")){report("Prototype supports ASCII text only, except literal %s");return@button};send("input text '"+s.replace(" ","%s").replace("'","'\\''")+"'");input.text.clear()})
 fun row(vararg items:Pair<String,Int>){val r=LinearLayout(this);for((name,k) in items){val b=button(name){key(k)};r.addView(b,LinearLayout.LayoutParams(0,dp(52),1f).apply{setMargins(dp(3),dp(3),dp(3),dp(3))})};root.addView(r)}
 row("Back" to 4,"Home" to 3,"Menu" to 82);row("↑" to 19,"OK" to 23,"↓" to 20);row("←" to 21,"Enter" to 66,"→" to 22);row("Vol −" to 25,"Mute" to 164,"Vol +" to 24);row("Previous" to 88,"Play/Pause" to 85,"Next" to 87);row("Delete" to 67,"Page up" to 92,"Page down" to 93)
 root.addView(label("BRAVE STUDIOS • Local network prototype",12f))
 }
 inner class Pad:View(this){private var x=0f;private var y=0f;private var start=0L;private val p=Paint(3).apply{color=orange;textSize=dp(15).toFloat();textAlign=Paint.Align.CENTER};init{background=bg(Color.WHITE);isClickable=true}
 override fun onDraw(c:Canvas){super.onDraw(c);c.drawText("TV TOUCH SURFACE",width/2f,height/2f,p)}
 override fun onTouchEvent(e:MotionEvent):Boolean{when(e.actionMasked){MotionEvent.ACTION_DOWN->{parent.requestDisallowInterceptTouchEvent(true);x=e.x;y=e.y;start=e.eventTime;return true};MotionEvent.ACTION_MOVE->return true;MotionEvent.ACTION_UP->{parent.requestDisallowInterceptTouchEvent(false);fun tx(v:Float)=(v/width*widthTV).toInt().coerceIn(0,widthTV-1)
 fun ty(v:Float)=(v/height*heightTV).toInt().coerceIn(0,heightTV-1)
 val a=tx(x);val b=ty(y);val c=tx(e.x);val d=ty(e.y);if(abs(e.x-x)+abs(e.y-y)<dp(10)){if(e.eventTime-start>500)send("input swipe $a $b $a $b 700") else send("input tap $a $b")}else send("input swipe $a $b $c $d ${(e.eventTime-start).coerceIn(100,700)}");performClick();return true};MotionEvent.ACTION_CANCEL->{parent.requestDisallowInterceptTouchEvent(false);return true}};return true}
 override fun performClick():Boolean{super.performClick();return true}}
 override fun onDestroy(){worker.execute{adb?.close()};worker.shutdown();super.onDestroy()}
}
