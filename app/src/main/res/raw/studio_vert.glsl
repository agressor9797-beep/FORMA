attribute vec3 position;
attribute vec3 normal;
attribute vec3 surface;
attribute vec2 baked;
varying mediump vec2 lighting;
varying mediump vec3 viewPos;
uniform mat4 rotation;
uniform vec4 framing;
uniform vec2 gripMotion;
uniform mediump float held;
uniform vec3 material;
varying mediump vec3 N;
varying mediump vec3 T;
varying mediump vec3 uv;
varying mediump vec3 local;
void main(){
    local=position/16000.0;
    // Values 16..271 mark the continuous skin and store the thumb
    // influence interpolated from the original rig's bone weights.
    float m=surface.z;
    if(m>=16.) {
        local+=vec3(.39,.73,.47)*gripMotion.x*((m-16.)/255.);
        m=5.;
    }
    vec3 p=(rotation*vec4(local,1.0)).xyz;
    if(surface.z==10.0) {
        // Leave the wrist in object space. Ease the sleeve out of the viewport
        // towards the player's elbow even at the ends of the inspection arc.
        float sleeve=smoothstep(.02,.99,(surface.x-2724.)/1352.);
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
    // Forearms extend much closer to the eye than the studio models.
    float depthScale=mix(.64,.35,held);
    gl_Position=vec4(p.xy*framing.xy+framing.zw*w,-p.z*depthScale,w);
    N=mat3(rotation)*(normal/16000.0);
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
