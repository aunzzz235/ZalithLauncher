package net.kdt.pojavlaunch.customcontrols;

import android.content.Context;
import android.net.Uri;
import android.util.DisplayMetrics;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.kdt.pojavlaunch.LwjglGlfwKeycode;

/** Z3 importer based on the documented Zalith Launcher 2 JSON data model.
 * Upstream format: MovTery and contributors, GPL-3.0-or-later.
 * LayerController/data/{NormalData,JoystickData,ButtonPosition,ButtonSize}.kt.
 * Flattened import is intentionally explicit about unsupported elements. */
public final class Z3ControlImporter {
    private static final int MAX_BYTES=2*1024*1024, MAX_WIDGETS=500;
    public static final class Result {
        public final CustomControls layout;
        public final List<String> warnings = new ArrayList<>();
        Result(CustomControls layout) { this.layout=layout; }
        public String summary() {
            StringBuilder s=new StringBuilder("Buttons: "+layout.mControlDataList.size()+"; joysticks: "+layout.mJoystickDataList.size());
            for(int i=0;i<Math.min(20,warnings.size());i++) s.append("\n• ").append(warnings.get(i));
            if(warnings.size()>20) s.append("\n… ").append(warnings.size()-20).append(" more warnings");
            return s.toString();
        }
        public File save(File dir) throws IOException {
            if(!dir.isDirectory() && !dir.mkdirs() && !dir.isDirectory()) throw new IOException("Cannot create control directory");
            File out=File.createTempFile("Z3-Zalith2-", ".json", dir);
            try { layout.save(out.getAbsolutePath()); return out; }
            catch(IOException | RuntimeException e){ out.delete(); throw e; }
        }
    }
    public static Result read(Context ctx, Uri uri) throws IOException, JSONException {
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        try(InputStream in=ctx.getContentResolver().openInputStream(uri)) {
            if(in==null) throw new IOException("Cannot open control file");
            byte[] buf=new byte[8192]; int n;
            while((n=in.read(buf))!=-1) {
                if(out.size()+n>MAX_BYTES) throw new IOException("Control file exceeds 2 MiB");
                out.write(buf,0,n);
            }
        }
        JSONObject root=new JSONObject(out.toString("UTF-8"));
        if(!root.has("layers")) {
            if(root.has("mControlDataList") || root.has("mDrawerDataList") || root.has("mJoystickDataList")) return null;
            throw new JSONException("Unrecognized control layout");
        }
        return convert(root,ctx.getResources().getDisplayMetrics());
    }
    private static JSONArray array(JSONObject obj,String key){JSONArray a=obj.optJSONArray(key);return a==null?new JSONArray():a;}
    private static String label(JSONObject obj,String key,String fallback){
        Object o=obj.opt(key);
        return o instanceof JSONObject?((JSONObject)o).optString("default",fallback):o instanceof String?(String)o:fallback;
    }
    private static float bounded(double n,float lo,float hi) {return (float)(Double.isFinite(n)?Math.max(lo,Math.min(hi,n)):lo);}
    private static int key(JSONObject ev) throws Exception {
        String t=ev.getString("type"),k=ev.getString("key");
        if("key".equals(t) && k.startsWith("GLFW_KEY_")) {
            int code=LwjglGlfwKeycode.class.getField(k).getInt(null);
            if(code<=0 || code>348 || "GLFW_KEY_LAST".equals(k)) throw new IllegalArgumentException(k);
            return code;
        }
        if("launcher_event".equals(t)||"key".equals(t)){
            switch(k){
                case "GLFW_MOUSE_BUTTON_LEFT":case "GLFW_MOUSE_BUTTON_1":return -3;
                case "GLFW_MOUSE_BUTTON_RIGHT":case "GLFW_MOUSE_BUTTON_2":return -4;
                case "GLFW_MOUSE_BUTTON_MIDDLE":case "GLFW_MOUSE_BUTTON_3":return -6;
                case "launcher.event.switch_ime":return -1;
                case "launcher.event.switch_menu":return -9;
                case "launcher.event.scroll_up":case "launcher.event.scroll_up.single":return -7;
                case "launcher.event.scroll_down":case "launcher.event.scroll_down.single":return -8;
            }
        }
        throw new IllegalArgumentException("Unsupported event: "+t+" / "+k);
    }
    private static boolean visible(String type,boolean game){
        if("always".equals(type))return true;
        return game?"in_game".equals(type):"in_menu".equals(type);
    }
    private static int color(JSONObject style,String key,int fallback){
        long n=style.optLong(key,fallback & 0xffffffffL);
        return (int)((n>>>32)!=0?n>>>32:n);
    }
    private static void style(ControlData d,JSONObject styles,String id,Result result){
        JSONObject st=styles.optJSONObject(id);
        if(st==null)return;
        JSONObject cfg=st.optJSONObject(st.optBoolean("commonStyle",true)?"lightStyle":"darkStyle");
        if(cfg==null)return;
        d.opacity=bounded(cfg.optDouble("alpha",1),0,1);
        d.bgColor=color(cfg,"backgroundColor",0x80000000);
        d.strokeColor=color(cfg,"borderColor",0xffffffff);
        d.strokeWidth=bounded(cfg.optDouble("borderWidth",0),0,50);
        JSONObject radius=cfg.optJSONObject("borderRadius");
        if(radius!=null)d.cornerRadius=bounded(radius.optDouble("topStart",0)*2,0,100);
    }
    private static JSONObject indexed(JSONArray a)throws JSONException{
        JSONObject o=new JSONObject();for(int i=0;i<a.length();i++){JSONObject x=a.getJSONObject(i);o.put(x.optString("uuid"),x);}return o;
    }
    private static float size(JSONObject s,String axis,float w,float h){
        if("percentage".equals(s.optString("type"))){
            float ref="screen_width".equals(s.optString(axis+"Reference"))?w:h;
            return bounded(s.optDouble(axis+"Percentage",1400)*ref/10000.0,5,axis.equals("width")?w:h);
        }
        return bounded(s.optDouble(axis+"Dp",50),5,axis.equals("width")?w:h);
    }
    private static String pos(JSONObject p,String axis){return (axis.equals("x")?"(${screen_width} - ${width})":"(${screen_height} - ${height})")+" * "+bounded(p.optDouble(axis,5000)/10000,0,1);}
    private static void geometry(ControlData d,JSONObject p,float w,float h,float density) {
        d.setWidth(w*density);d.setHeight(h*density);
        d.dynamicX=pos(p,"x");d.dynamicY=pos(p,"y");
    }
    private static boolean standardJoystick(JSONObject j){
        JSONObject directions=j.optJSONObject("directionEvents");
        if(directions==null)return true;
        String[] names={"north","south","west","east","north_east","north_west","south_east","south_west"};
        String[][] keys={{"W"},{"S"},{"A"},{"D"},{"W","D"},{"W","A"},{"S","D"},{"S","A"}};
        try{
            for(int i=0;i<names.length;i++){
                JSONArray events=directions.getJSONArray(names[i]);
                Set<Integer> actual=new HashSet<>();
                for(int n=0;n<events.length();n++)actual.add(key(events.getJSONObject(n)));
                Set<Integer> expected=new HashSet<>();for(String k:keys[i])expected.add((int)k.charAt(0));
                if(!actual.equals(expected))return false;
            }
            JSONArray lock=j.optJSONArray("lockEvents");
            return !j.optBoolean("canLock",true)||lock==null||(lock.length()==1&&key(lock.getJSONObject(0))==341);
        }catch(Exception e){return false;}
    }
    public static Result convert(JSONObject root,DisplayMetrics dm)throws JSONException{
        CustomControls layout=new CustomControls();
        Result result=new Result(layout);
        JSONObject info=root.optJSONObject("info");if(info!=null){
            layout.mControlInfoDataList.name=label(info,"name","Zalith 2 import");
            layout.mControlInfoDataList.author=label(info,"author","Unknown");
            layout.mControlInfoDataList.desc=label(info,"description","");
            layout.mControlInfoDataList.version=info.optString("versionName","1");
        }
        result.warnings.add("Layer switching, localized labels, pressed styles and custom text are not supported by the Z1 engine. Review converted layout before playing.");
        float density=Math.max(0.1f,dm.density);
        float w=Math.max(dm.widthPixels,dm.heightPixels)/density,h=Math.min(dm.widthPixels,dm.heightPixels)/density;
        JSONObject styles=indexed(array(root,"styles"));
        JSONArray layers=root.getJSONArray("layers");
        if(layers.length()>100)throw new JSONException("Too many layers");
        int count=0;
        for(int l=0;l<layers.length();l++){
            JSONObject layer=layers.getJSONObject(l);
            String layerName=layer.optString("name","Layer "+l),lv=layer.optString("visibilityType","always");
            JSONArray buttons=array(layer,"normalButtons"),joysticks=array(layer,"joystickButtons");
            count+=buttons.length()+joysticks.length()+array(layer,"textBoxes").length();
            if(count>MAX_WIDGETS)throw new JSONException("Too many widgets");
            if(layer.optBoolean("hide")){result.warnings.add("Hidden layer skipped: "+layerName);continue;}
            if(array(layer,"textBoxes").length()>0)result.warnings.add("Text boxes skipped in "+layerName);
            for(int i=0;i<buttons.length();i++){
                JSONObject button=buttons.getJSONObject(i);
                String name=label(button,"text","Button"),bv=button.optString("visibilityType","always");
                try{
                    JSONArray events=array(button,"clickEvents");
                    if(events.length()==0 || events.length()>4)throw new IllegalArgumentException("requires 1–4 supported events");
                    int[] keys=new int[4];for(int e=0;e<events.length();e++)keys[e]=key(events.getJSONObject(e));
                    JSONObject p=button.getJSONObject("position"),s=button.getJSONObject("buttonSize");
                    float bw=size(s,"width",w,h),bh=size(s,"height",w,h);
                    if("wrap_content".equals(s.optString("type")))result.warnings.add(name+": automatic size approximated");
                    ControlData d=new ControlData(name,keys,pos(p,"x"),pos(p,"y"),bw,bh,button.optBoolean("isToggleable"),1,0x80000000,0xffffffff,0,0,
                        visible(lv,true)&&visible(bv,true),visible(lv,false)&&visible(bv,false),button.optBoolean("isSwipple"),button.optBoolean("isPenetrable"));
                    if(!d.displayInGame&&!d.displayInMenu)throw new IllegalArgumentException("conflicting visibility");
                    style(d,styles,button.optString("buttonStyle"),result);
                    layout.mControlDataList.add(d);
                }catch(Exception e){result.warnings.add("Skipped "+name+": "+e.getMessage());}
            }
            for(int i=0;i<joysticks.length();i++){
                JSONObject joy=joysticks.getJSONObject(i);
                if(!standardJoystick(joy)){result.warnings.add("Skipped custom joystick in "+layerName);continue;}
                JSONObject p=joy.getJSONObject("position");
                String bv=joy.optString("visibilityType","always");
                ControlJoystickData d=new ControlJoystickData();
                d.name="Joystick";d.keycodes=new int[4];d.opacity=1;d.bgColor=0x80000000;d.strokeColor=0xffffffff;
                float z="dp".equals(joy.optString("sizeType"))?bounded(joy.optDouble("sizeDp",120),20,h):bounded(joy.optDouble("sizePercentage",2500)*h/10000,20,h);
                geometry(d,p,z,z,density);
                d.displayInGame=visible(lv,true)&&visible(bv,true);d.displayInMenu=visible(lv,false)&&visible(bv,false);
                if(!d.displayInGame&&!d.displayInMenu)continue;
                d.forwardLock=joy.optBoolean("canLock",true);d.absolute="touch".equals(joy.optString("triggerMode"));
                layout.mJoystickDataList.add(d);
                result.warnings.add("Joystick style, dead zone and lock threshold use Z1 defaults.");
            }
        }
        if(layout.mControlDataList.isEmpty()&&layout.mJoystickDataList.isEmpty())throw new JSONException("No compatible visible controls found");
        return result;
    }
}
