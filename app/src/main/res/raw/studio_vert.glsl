attribute vec3 position;
attribute vec3 normal;
attribute vec3 surface;
attribute vec2 baked;
varying mediump vec2 lighting;
varying mediump vec3 viewPos;
uniform mat4 rotation;
uniform vec4 framing;
uniform vec2 gripMotion;
uniform vec3 material;
varying mediump vec3 N;
varying mediump vec3 T;
varying mediump vec3 uv;
varying mediump vec3 local;
void main(){
    local=position/16000.0;
    // Along each thumb the first UV coordinate runs from heel to tip.
    // Let the pad lift and settle without pulling the seam out of the palm.
    if(surface.z==9.0) {
        float thumb=smoothstep(.22,.96,surface.x/2048.);
        local+=vec3(.54,.77,.48)*gripMotion.x*thumb;
    }
    vec3 p=(rotation*vec4(local,1.0)).xyz;
    if(surface.z==10.0) {
        // Leave the wrist in object space. Ease the sleeve out of the viewport
        // towards the player's elbow even at the ends of the inspection arc.
        float sleeve=smoothstep(.02,.99,surface.x/2048.-1.);
        p.z=mix(p.z,local.z,sleeve);
        p.y-=sleeve*.59;
        p.x=mix(p.x,local.x,sleeve*.86);
        // Keep both ends pinned. Fabric follows the wrist with a short delay.
        float lag=sleeve*(1.-sleeve)*gripMotion.y;
        p.xy+=vec2(.24,-.11)*lag;
    }
    viewPos=p;
    lighting=baked;
    float w=1.0-p.z*0.17;
    gl_Position=vec4(p.xy*framing.xy+framing.zw*w,-p.z*0.64,w);
    N=mat3(rotation)*(normal/16000.0);
    float m=surface.z;
    T=vec3(0.);
    if(m>4.5) {
        vec3 n=normalize(normal);
        vec3 ref=abs(n.z)>.94 ? vec3(0.,1.,0.) : vec3(0.,0.,1.);
        vec3 a=normalize(cross(ref,n));
        float angle=(baked.y-.5)*6.2831853;
        T=mat3(rotation)*(cos(angle)*a+sin(angle)*cross(n,a));
    }
    if(m==2.0) m=material.x;
    if(m==3.0) m=material.y;
    if(m==4.0) m=material.z;
    uv=vec3(surface.xy/4096.0,m);
}
