package com.mark.screenlingo;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Matrix;
import android.graphics.RuntimeShader;
import android.graphics.Shader;
import android.graphics.RectF;
import androidx.annotation.RequiresApi;

/** One scene, one optical choice per pixel. The selected lens replaces the base, never layers over it. */
@RequiresApi(33)
final class OpticalShader {
    private static final String SOURCE =
        "uniform shader scene;\n"+
        "uniform float2 center; uniform float2 halfSize; uniform float2 bounds;\n"+
        "uniform float pad; uniform float density; uniform float pressure; uniform float3 selectionColor;\n"+
        "uniform float3 surfaceColor; uniform float railAlpha; uniform float lensAlpha; uniform float darkMode;\n"+
        "float2 curve(float2 p,float2 h){return float2(sign(p.x)*max(abs(p.x)-max(0.0,h.x-h.y),0.0),p.y);}\n"+
        "half4 main(float2 p){\n"+
        "  float2 q=curve(p-center,halfSize);\n"+
        "  float depth=halfSize.y-length(q);\n"+
        "  float selected=smoothstep(0.0,density,depth);\n"+
        "  float2 outer=curve(p-bounds*0.5,bounds*0.5);\n"+
        "  float outerDepth=bounds.y*0.5-length(outer);\n"+
        "  float rim=1.0-smoothstep(0.0,8.0*density,outerDepth);\n"+
        "  float2 outerN=outer/max(0.001,length(outer));\n"+
        "  float2 shift=outerN*rim*2.2*density;\n"+
        "  float lighting=0.04*rim*max(0.0,-outerN.y);\n"+
        "  float darkening=0.018+0.045*rim*max(0.0,outerN.y);\n"+
        "  if(depth>0.0){\n"+
        "    float2 n=q/max(0.001,length(q));\n"+
        "    float bevel=(10.0+2.0*pressure)*density;\n"+
        "    float edge=1.0-smoothstep(0.0,bevel,depth);\n"+
        "    float envelope=smoothstep(0.0,2.0*density,depth);\n"+
        "    float zoom=0.026+0.035*pressure;\n"+
        "    float2 convex=(center-p)*(zoom+0.026)*(1.0-edge);\n"+
        "    float2 concave=n*edge*(5.0+3.0*pressure)*density;\n"+
        "    shift=mix(shift,(convex+concave)*envelope,selected);\n"+
        "    lighting=mix(lighting,edge*edge*max(0.0,-n.y)*0.21,selected);\n"+
        "    darkening=mix(darkening,0.12+0.10*edge*max(0.0,n.y),selected);\n"+
        "  }\n"+
        "  float2 uv=clamp(p+shift,float2(0.5-pad),bounds+float2(pad-0.5));\n"+
        "  half4 col=scene.eval(uv);\n"+
        "  col.rgb*=half(1.0-darkening*0.28);\n"+
        "  col.rgb=mix(col.rgb,half3(surfaceColor),half(railAlpha-0.08*rim));\n"+
        "  col.rgb=mix(col.rgb,half3(selectionColor),half(selected*(lensAlpha-0.07*pressure)));\n"+
        "  col.rgb=mix(col.rgb,half3(1.0),half(lighting*(0.45-0.22*darkMode)));\n"+
        "  return half4(col.rgb,1.0);\n"+
        "}\n";
    private final RuntimeShader runtime=new RuntimeShader(SOURCE);
    private final Matrix matrix=new Matrix();
    private Bitmap last;
    private BitmapShader scene;
    Shader configure(Bitmap image,RectF rect,float width,float height,float pad,float density,float pressure,int selectedColor,int surfaceColor,float railAlpha,float lensAlpha,boolean dark){
        if(last!=image){last=image;scene=new BitmapShader(image,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP);}
        matrix.setScale((width+2*pad)/image.getWidth(),(height+2*pad)/image.getHeight());
        matrix.postTranslate(-pad,-pad);scene.setLocalMatrix(matrix);
        runtime.setInputShader("scene",scene);
        runtime.setFloatUniform("center",rect.centerX(),rect.centerY());
        runtime.setFloatUniform("halfSize",rect.width()/2,rect.height()/2);
        runtime.setFloatUniform("bounds",width,height);
        runtime.setFloatUniform("pad",pad);runtime.setFloatUniform("density",density);
        runtime.setFloatUniform("pressure",pressure);
        runtime.setFloatUniform("selectionColor",android.graphics.Color.red(selectedColor)/255f,android.graphics.Color.green(selectedColor)/255f,android.graphics.Color.blue(selectedColor)/255f);
        runtime.setFloatUniform("surfaceColor",android.graphics.Color.red(surfaceColor)/255f,android.graphics.Color.green(surfaceColor)/255f,android.graphics.Color.blue(surfaceColor)/255f);
        runtime.setFloatUniform("railAlpha",railAlpha);runtime.setFloatUniform("lensAlpha",lensAlpha);runtime.setFloatUniform("darkMode",dark?1f:0f);
        return runtime;
    }
}
