attribute vec3 position;
attribute vec3 normal;
attribute vec3 surface;
attribute vec2 baked;
varying mediump vec2 lighting;
varying mediump vec3 viewPos;
uniform mat4 rotation;
uniform vec4 framing;
uniform vec3 material;
varying mediump vec3 N;
varying mediump vec3 uv;
varying mediump vec3 local;
void main(){
    local=position/16000.0;
    vec3 p=(rotation*vec4(local,1.0)).xyz;
    if(surface.z==10.0) {
        // Leave the wrist in object space. Ease the sleeve out of the viewport
        // towards the player's elbow even at the ends of the inspection arc.
        float sleeve=smoothstep(.04,1.,surface.x/24576.);
        p.z=mix(p.z,local.z,sleeve);
        p.y-=sleeve*.46;
        p.x=mix(p.x,local.x,sleeve*.73);
    }
    viewPos=p;
    lighting=baked;
    float w=1.0-p.z*0.17;
    gl_Position=vec4(p.xy*framing.xy+framing.zw*w,-p.z*0.64,w);
    N=mat3(rotation)*(normal/16000.0);
    float m=surface.z;
    if(m==2.0) m=material.x;
    if(m==3.0) m=material.y;
    if(m==4.0) m=material.z;
    uv=vec3(surface.xy/4096.0,m);
}
