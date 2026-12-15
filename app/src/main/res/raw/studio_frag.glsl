precision mediump float;
varying vec3 N;
varying vec3 uv;
varying vec3 local;
uniform sampler2D paint;
uniform sampler2D wearMap;
uniform float wear;
uniform float polish;
uniform float eclipse;
void main(){
    vec3 n=normalize(N);
    if(n.z<0.0) n=-n;
    vec3 color=vec3(.195,.22,.26);
    vec3 spec=vec3(.66,.73,.85);
    float gloss=.65;
    vec2 st=1.0-abs(mod(uv.xy,2.0)-1.0);
    if(uv.z>2.5) {
        color=vec3(.93,.57,.125);
        spec=vec3(1.0,.76,.32);
        gloss=1.0;
    } else if(uv.z>1.5) {
        color=vec3(.36,.39,.45);
    } else if(uv.z>.5) {
        color=texture2D(paint,st).rgb;
        gloss=polish;
        spec=mix(vec3(.32),color,.44);
    }
    float scratches=texture2D(wearMap,local.xy*vec2(.5,1.35)+.5).r;
    float exposed=smoothstep(.04,.59,scratches)*wear;
    color=mix(color,vec3(.68,.69,.72),exposed*.86);
    color=mix(color,vec3(dot(color,vec3(.30,.59,.11))),wear*.26);
    vec3 r=reflect(vec3(0.,0.,-1.),n);
    float key=max(0.,dot(n,normalize(vec3(-.48,.76,.68))));
    float edge=pow(1.-clamp(n.z,0.,1.),3.);
    float strip=pow(max(0.,dot(r,normalize(vec3(-.28,.78,.62)))),10.+gloss*34.);
    float fill=pow(max(0.,dot(r,normalize(vec3(.72,.18,.7)))),14.);
    float top=smoothstep(.62,.85,r.y)*.54;
    vec3 lit=color*(.56+.61*key+.11*n.z)+spec*(.17+.8*gloss)*(strip+fill*.53+top+.57*edge);
    if(eclipse>=0.0 && uv.z>0.5 && uv.z<1.5) {
        vec3 stone=texture2D(paint,st).rgb;
        float veins=smoothstep(.04,.48,stone.r-stone.b);
        float pulse=.5+.5*cos(12.56637*eclipse);
        float distanceFromSun=length(vec2(local.x-.19,local.y-.15));
        float front=.5+.5*cos(6.283185*(distanceFromSun*2.8+stone.g*.21-eclipse*2.));
        float flow=front*front*front;
        vec3 fire=mix(vec3(1.,.31,.015),vec3(1.,.95,.49),flow);
        lit=mix(lit,fire,veins*(.3+.6*flow)) + veins*fire*(.18+.48*pulse+.44*flow);
        lit+=vec3(.21,.084,.012)*pulse*smoothstep(.12,1.,stone.r);
    }
    gl_FragColor=vec4(lit,1.);
}
