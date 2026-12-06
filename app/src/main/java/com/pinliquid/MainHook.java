package com.pinliquid;

import android.animation.Animator;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.LinearInterpolator;
import android.widget.TextView;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.WeakHashMap;
import de.robv.android.xposed.*;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

public final class MainHook implements IXposedHookLoadPackage {
    private static final int PIN_ENTRY=0x7e0a09e2, DIGIT_TEXT=0x7e0a03e9, LETTERS=0x7e0a0682;
    private static final int MESSAGE=0x7e0a0b9f, EMERGENCY=0x7e0a0471, EMERGENCY_FLEX=0x7e0a0472;
    private static final WeakHashMap<View,WeakReference<Session>> SESSIONS=new WeakHashMap<>();
    private static final WeakHashMap<View,WeakReference<Session>> DOTS=new WeakHashMap<>();
    private static final WeakHashMap<View,WeakReference<Session>> KEYS=new WeakHashMap<>();
    private static final ThreadLocal<Session> OPENING=new ThreadLocal<>();
    private static boolean logged;
    private static void log(String message,Throwable t){XposedBridge.log("PinLiquid Premium "+message+(t==null?"":" "+t));}
    private static Session lookup(WeakHashMap<View,WeakReference<Session>> map,View v){
        WeakReference<Session> ref=map.get(v);Session s=ref==null?null:ref.get();
        return s!=null&&s.active?s:null;
    }
    private static Session rootOf(View v){for(View a=v;a!=null;){
        Session s=lookup(SESSIONS,a);if(s!=null)return s;
        a=a.getParent() instanceof View?(View)a.getParent():null;
    }return null;}
    private static Session controller(Object c){Object v=XposedHelpers.getObjectField(c,"mView");return v instanceof View?rootOf((View)v):null;}
    private static void keys(View v,ArrayList<View> list){
        if(v.getClass().getSimpleName().equals("SecNumPadKey")){list.add(v);return;}
        if(v instanceof ViewGroup g)for(int i=0;i<g.getChildCount();i++)keys(g.getChildAt(i),list);
    }
    private static boolean resource(View v,int id,String name){
        try{return v!=null&&v.getId()==id&&v.getResources().getResourceEntryName(id).equals(name);}catch(Throwable t){return false;}
    }
    @Override public void handleLoadPackage(XC_LoadPackage.LoadPackageParam p){
        if(!"com.android.systemui".equals(p.packageName))return;
        try{
            ClassLoader l=p.classLoader;
            Class<?> root=XposedHelpers.findClass("com.android.keyguard.KeyguardSecPINView",l);
            Class<?> digit=XposedHelpers.findClass("com.android.keyguard.SecNumPadKey",l);
            Class<?> dots=XposedHelpers.findClass("com.android.keyguard.PasswordTextView",l);
            Class<?> chars=XposedHelpers.findClass("com.android.keyguard.PasswordTextView$CharState",l);
            Class<?> pinController=XposedHelpers.findClass("com.android.keyguard.KeyguardSecPinViewController",l);
            Class<?> error=XposedHelpers.findClass("com.android.keyguard.KeyguardPinBasedInputViewController",l);
            Class<?> msg=XposedHelpers.findClass("com.android.keyguard.KeyguardSecMessageAreaController",l);
            // Validate all required members before attaching any visual session.
            XposedHelpers.findMethodExact(root,"onFinishInflate");
            XposedHelpers.findMethodExact(digit,"updateViewStyle");
            XposedHelpers.findMethodExact(dots,"onDraw",Canvas.class);
            XposedHelpers.findMethodExact(chars,"startDotAppearAnimation",long.class);
            XposedHelpers.findMethodExact(pinController,"startAppearAnimation");
            XposedHelpers.findMethodExact(error,"startErrorAnimation");
            XposedHelpers.findMethodExact(msg,"displayFailedAnimation");
            XposedHelpers.findField(dots,"mTextChars");
            XposedHelpers.findField(chars,"currentWidthFactor");
            XposedHelpers.findField(chars,"currentTextSizeFactor");
            XposedHelpers.findField(chars,"currentDotSizeFactor");
            XposedHelpers.findField(chars,"this$0");
            XposedHelpers.findField(pinController,"mBottomView");
            XposedHelpers.findAndHookMethod(dots,"onDraw",Canvas.class,new XC_MethodHook(){
                @Override protected void beforeHookedMethod(MethodHookParam h){
                    Session s=lookup(DOTS,(View)h.thisObject);
                    if(s==null)return;
                    try{if(s.dots.draw((Canvas)h.args[0]))h.setResult(null);}
                    catch(Throwable t){s.fail("dot drawing",t);}
                }
            });
            XposedHelpers.findAndHookMethod(chars,"startDotAppearAnimation",long.class,new XC_MethodHook(){
                @Override protected void afterHookedMethod(MethodHookParam h){
                    if(h.hasThrowable())return;
                    try{
                        Object owner=XposedHelpers.getObjectField(h.thisObject,"this$0");
                        if(owner instanceof View){
                            Session s=lookup(DOTS,(View)owner);
                            if(s!=null)s.dots.enteredVisual(h.thisObject);
                        }
                    }catch(Throwable t){log("dot appearance fallback",t);}
                }
            });
            // Confirmed bytecode is purely visual. Never hook authentication/reset methods.
            XposedHelpers.findAndHookMethod(error,"startErrorAnimation",new XC_MethodHook(){
                @Override protected void beforeHookedMethod(MethodHookParam h){
                    try{Session s=controller(h.thisObject);if(s!=null&&s.dots.error())h.setResult(null);}
                    catch(Throwable t){log("stock error animation retained",t);}
                }
            });
            XposedHelpers.findAndHookMethod(msg,"displayFailedAnimation",new XC_MethodHook(){
                @Override protected void beforeHookedMethod(MethodHookParam h){
                    try{Session s=controller(h.thisObject);if(s!=null&&s.dots.error())h.setResult(null);}
                    catch(Throwable t){log("stock message animation retained",t);}
                }
            });
            XposedHelpers.findAndHookMethod(digit,"updateViewStyle",new XC_MethodHook(){
                @Override protected void afterHookedMethod(MethodHookParam h){
                    if(h.hasThrowable())return;
                    Session s=lookup(KEYS,(View)h.thisObject);
                    if(s!=null)try{s.style((View)h.thisObject);}catch(Throwable t){s.fail("key restyle",t);}
                }
            });
            installOpening(l,pinController);
            // Last hook installed: other callbacks are inactive until a full session validates.
            XposedHelpers.findAndHookMethod(root,"onFinishInflate",new XC_MethodHook(){
                @Override protected void afterHookedMethod(MethodHookParam h){
                    if(h.hasThrowable())return;
                    try{
                        ViewGroup v=(ViewGroup)h.thisObject;
                        v.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){
                            public void onViewAttachedToWindow(View w){w.post(()->activate(v));}
                            public void onViewDetachedFromWindow(View w){Session s=lookup(SESSIONS,w);if(s!=null)s.restore();}
                        });
                        if(v.isAttachedToWindow())v.post(()->activate(v));
                    }catch(Throwable t){log("native inflate retained",t);}
                }
            });
            log("validated SM-S911B visual hooks",null);
        }catch(Throwable t){log("required members missing; stock UI retained",t);}
    }
    private static void installOpening(ClassLoader l,Class<?> controller){
        // Native appearance lifecycle stays intact. Scope retiming only to this call and exact target.
        try{
            Class<?> spring=XposedHelpers.findClass("androidx.dynamicanimation.animation.SpringAnimation",l);
            XposedHelpers.findMethodExact(spring,"start");
            XposedHelpers.findMethodExact(spring,"skipToEnd");
            XposedHelpers.findField(spring,"mTarget");
            XposedHelpers.findAndHookMethod(spring,"start",new XC_MethodHook(){
                @Override protected void afterHookedMethod(MethodHookParam h){
                    Session s=OPENING.get();
                    if(s==null||h.hasThrowable())return;
                    try{if(XposedHelpers.getObjectField(h.thisObject,"mTarget")==s.bottom)
                        XposedHelpers.callMethod(h.thisObject,"skipToEnd");}
                    catch(Throwable t){log("stock scale retained",t);}
                }
            });
            XposedBridge.hookAllMethods(ObjectAnimator.class,"start",new XC_MethodHook(){
                @Override protected void beforeHookedMethod(MethodHookParam h){
                    Session s=OPENING.get();
                    if(s==null)return;
                    try{
                        ObjectAnimator a=(ObjectAnimator)h.thisObject;
                        if(a.getTarget()==s.bottom&&"alpha".equals(a.getPropertyName())){
                            a.setDuration(PremiumSpec.REVEAL_MS);a.setInterpolator(new LinearInterpolator());
                        }
                    }catch(Throwable t){log("stock opening alpha retained",t);}
                }
            });
            XposedHelpers.findAndHookMethod(controller,"startAppearAnimation",new XC_MethodHook(){
                @Override protected void beforeHookedMethod(MethodHookParam h){
                    try{Session s=controller(h.thisObject);if(s==null)return;
                        Object bottom=XposedHelpers.getObjectField(h.thisObject,"mBottomView");
                        if(bottom instanceof View&&rootOf((View)bottom)==s){
                            s.bottom=(View)bottom;OPENING.set(s);
                        }
                    }catch(Throwable t){log("stock appearance retained",t);}
                }
                @Override protected void afterHookedMethod(MethodHookParam h){
                    Session s=OPENING.get();OPENING.remove();
                    if(s!=null&&!h.hasThrowable())try{s.reveal();}catch(Throwable t){log("appearance fallback",t);}
                }
            });
        }catch(Throwable t){log("optional appearance retiming unavailable; stock preserved",t);}
    }
    private static void activate(ViewGroup root){
        if(!root.isAttachedToWindow()||lookup(SESSIONS,root)!=null)return;
        Session s=null;
        try{
            if(root.getResources().getConfiguration().orientation!=android.content.res.Configuration.ORIENTATION_PORTRAIT)return;
            s=new Session(root);
            s.install();
        }catch(Throwable t){if(s!=null)s.restore();log("validation failed; stock preserved",t);}
    }
    private static final class Saved {
        final View view;Drawable background,foreground;ColorStateList tint;
        android.animation.StateListAnimator animator; final int[] padding;
        final PremiumGlass glass;
        TextView digit,letters;ColorStateList digitColor;Typeface type;float size;int letterVis;
        Saved(View v,boolean pill){
            view=v;glass=new PremiumGlass(v,pill);background=v.getBackground();foreground=v.getForeground();
            tint=v.getBackgroundTintList();animator=v.getStateListAnimator();
            padding=new int[]{v.getPaddingLeft(),v.getPaddingTop(),v.getPaddingRight(),v.getPaddingBottom()};
        }
        void style(){
            if(view.getBackground()!=glass){
                background=view.getBackground();foreground=view.getForeground();tint=view.getBackgroundTintList();
                animator=view.getStateListAnimator();
                view.setBackgroundTintList(null);view.setBackground(glass);
                view.setPadding(padding[0],padding[1],padding[2],padding[3]);
            }
            Drawable f=view.getForeground();
            if(f instanceof android.graphics.drawable.RippleDrawable||(f!=null&&f.getClass().getSimpleName().equals("SeslRecoilDrawable")))view.setForeground(null);
            if(view.getStateListAnimator()!=null)view.setStateListAnimator(null);
            View d=view.findViewById(DIGIT_TEXT),a=view.findViewById(LETTERS);
            if(d instanceof TextView t&&resource(d,DIGIT_TEXT,"digit_text")){
                if(digit!=t){digit=t;digitColor=t.getTextColors();type=t.getTypeface();size=t.getTextSize();}
                t.setAutoSizeTextTypeWithDefaults(TextView.AUTO_SIZE_TEXT_TYPE_NONE);
                t.setTextColor(Color.WHITE);t.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));
                t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,PremiumSpec.DIGIT_PT*PremiumGlass.unit(view));
                t.setGravity(android.view.Gravity.CENTER);
            }
            if(a instanceof TextView t&&resource(a,LETTERS,"klondike_text")){
                if(letters!=t){letters=t;letterVis=t.getVisibility();}t.setVisibility(View.GONE);
            }
        }
        void restore(){
            try{glass.stop();if(view.getBackground()==glass){
                view.setBackground(background);view.setBackgroundTintList(tint);view.setForeground(foreground);
                view.setStateListAnimator(animator);view.setPadding(padding[0],padding[1],padding[2],padding[3]);
            }}catch(Throwable t){log("drawable rollback",t);}
            try{if(digit!=null){digit.setTextColor(digitColor);digit.setTypeface(type);digit.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,size);}
                if(letters!=null)letters.setVisibility(letterVis);}
            catch(Throwable t){log("label rollback",t);}
        }
    }
    private static final class Session {
        final ViewGroup root;
        final View indicator,message;
        final PremiumDots dots;
        final ArrayList<Saved> saved=new ArrayList<>();
        final Drawable stockBackground;
        BlurBackdrop blur;
        View bottom;
        ValueAnimator fade;
        boolean active;
        final View.OnLayoutChangeListener layout=(v,a,b,c,d,e,f,g,h)->{
            if(active)try{for(Saved s:saved)s.style();}catch(Throwable t){fail("layout style",t);}
        };
        final android.view.ViewTreeObserver.OnPreDrawListener beforeDraw=()->{
            if(active)try{message();}catch(Throwable t){fail("message styling",t);}return true;
        };
        Session(ViewGroup r){
            root=r;stockBackground=r.getBackground();
            indicator=r.findViewById(PIN_ENTRY);message=r.findViewById(MESSAGE);
            if(!resource(indicator,PIN_ENTRY,"pinEntry")||!indicator.getClass().getSimpleName().equals("SecPasswordTextView")||
                !resource(message,MESSAGE,"sec_bouncer_message_area")||!(message instanceof TextView))
                throw new IllegalStateException("unexpected PIN/message hierarchy");
            dots=new PremiumDots(indicator);
            ArrayList<View> list=new ArrayList<>();keys(root,list);
            if(list.size()!=10)throw new IllegalStateException("expected ten native keys");
            for(View k:list){
                if(!resource(k.findViewById(DIGIT_TEXT),DIGIT_TEXT,"digit_text"))throw new IllegalStateException("unexpected numeral");
                saved.add(new Saved(k,false));
            }
            View emergency=r.findViewById(EMERGENCY),flex=r.findViewById(EMERGENCY_FLEX);
            if(resource(emergency,EMERGENCY,"emergency_call_button"))saved.add(new Saved(emergency,true));
            if(flex!=emergency&&resource(flex,EMERGENCY_FLEX,"emergency_call_button_flex"))saved.add(new Saved(flex,true));
        }
        void install(){
            for(Saved s:saved)s.style();
            active=true;
            WeakReference<Session> ref=new WeakReference<>(this);
            SESSIONS.put(root,ref);DOTS.put(indicator,ref);
            for(Saved s:saved)KEYS.put(s.view,ref);
            root.addOnLayoutChangeListener(layout);
            root.getViewTreeObserver().addOnPreDrawListener(beforeDraw);
            // The listeners retain this session until detach. No credentials or screenshots.
            WallpaperSource.load(root.getContext(),b->{
                if(!active||!root.isAttachedToWindow())return;
                try{
                    for(Saved s:saved)s.glass.wallpaper(b);
                    android.util.DisplayMetrics m=root.getResources().getDisplayMetrics();
                    if(b!=null&&root.getWidth()>=m.widthPixels*.88f&&root.getHeight()>=m.heightPixels*.8f&&
                        root.getBackground()==stockBackground&&(stockBackground==null||stockBackground instanceof android.graphics.drawable.ColorDrawable)){
                        blur=new BlurBackdrop(root);blur.setWallpaper(b);root.setBackground(blur);
                    }
                }catch(Throwable t){fail("wallpaper layer",t);}
            });
            log("premium session installed; native input untouched",null);
        }
        void style(View key){for(Saved s:saved)if(s.view==key){s.style();return;}}
        void message(){
            TextView t=(TextView)message;
            CharSequence text=t.getText();
            if(text==null)return;
            // Only exact normal/error resources; never rewrite attempt counts, lockout or other warnings.
            int[] ids={0x7e130b65,0x7e1309e0,0x7e130aca,0x7e130c7f};
            String[] names={"kg_none_pin_none_instructions","keyguard_enter_your_pin","kg_incorrect_pin","kg_wrong_pin_try_again"};
            for(int i=0;i<ids.length;i++)try{
                if(t.getResources().getResourceEntryName(ids[i]).equals(names[i])&&text.toString().equals(t.getResources().getString(ids[i]))){
                    t.setText(i<2?"Enter Password":"Incorrect Password.\nPlease try again.");break;
                }
            }catch(android.content.res.Resources.NotFoundException ignored){}
        }
        boolean underBottom(View v){for(View a=v;a!=null;){if(a==bottom)return true;a=a.getParent() instanceof View?(View)a.getParent():null;}return false;}
        void reveal(){
            if(!active||!ValueAnimator.areAnimatorsEnabled())return;
            // The stock bottom alpha animator has already been retimed, so do not double-fade descendants.
            if(fade!=null)fade.cancel();
            ArrayList<View> targets=new ArrayList<>();
            if(!underBottom(message)&&message.isShown())targets.add(message);
            if(!underBottom(indicator)&&indicator.isShown())targets.add(indicator);
            for(Saved s:saved)if(!underBottom(s.view)&&s.view.isShown())targets.add(s.view);
            float[] old=new float[targets.size()];for(int i=0;i<old.length;i++)old[i]=targets.get(i).getAlpha();
            fade=ValueAnimator.ofFloat(0f,1f);fade.setDuration(PremiumSpec.REVEAL_MS);fade.setInterpolator(new LinearInterpolator());
            fade.addUpdateListener(a->{float f=(float)a.getAnimatedValue();for(int i=0;i<old.length;i++)targets.get(i).setAlpha(old[i]*f);});
            fade.addListener(new android.animation.AnimatorListenerAdapter(){
                @Override public void onAnimationEnd(Animator a){for(int i=0;i<old.length;i++)targets.get(i).setAlpha(old[i]);}
            });
            fade.start();
        }
        void fail(String area,Throwable t){log(area,t);restore();}
        void restore(){
            active=false;SESSIONS.remove(root);DOTS.remove(indicator);
            try{if(fade!=null)fade.cancel();root.removeOnLayoutChangeListener(layout);
                if(root.getViewTreeObserver().isAlive())root.getViewTreeObserver().removeOnPreDrawListener(beforeDraw);
                if(blur!=null&&root.getBackground()==blur)root.setBackground(stockBackground);
            }catch(Throwable t){log("session rollback",t);}
            for(Saved s:saved){KEYS.remove(s.view);s.restore();}
            indicator.invalidate();
        }
    }
}
