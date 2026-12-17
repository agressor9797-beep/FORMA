precision mediump float;
varying vec3 N;
varying vec3 T;
uniform sampler2D contactMap;
uniform float held;
uniform sampler2D gloveColor;
uniform sampler2D gloveNormal;
varying vec3 uv;
varying vec3 local;
varying vec3 viewPos;
varying vec2 lighting;
uniform sampler2D paint;
uniform sampler2D wearMap;
uniform float wear;
uniform float polish;
uniform float eclipse;
uniform float voidEye;
uniform float film;

// Reflection of an elongated studio light. Lacquer resolves narrower highlights.
float panel(vec2 p,vec2 extent,float blur) {
    vec2 d=abs(p)-extent;
    return 1.0-smoothstep(-blur,blur,max(d.x,d.y));
}

void main(){
    vec3 n=normalize(N);
    if(n.z<0.0) n=-n;
    if(uv.z>4.5) {
        vec3 albedo=texture2D(gloveColor,uv.xy).rgb;
        vec3 detail=texture2D(gloveNormal,uv.xy).rgb;
        vec3 tangent=normalize(T);
        vec3 bitangent=cross(tangent,normalize(N));
        vec2 perturbation=(detail.rg-.5)*1.6;
        n=normalize(n+tangent*perturbation.x+bitangent*perturbation.y);
        float gloss=detail.b;
        float ao=.16+.84*lighting.x;
        vec3 key=normalize(vec3(-.44,.78,.62));
        vec3 viewDir=normalize(vec3(-viewPos.xy*.32,1.));
        vec3 halfVec=normalize(key+viewDir);
        float spec=pow(max(0.,dot(n,halfVec)),12.+55.*gloss);
        // Broad softbox reflection across coated panels and cool cloth sheen.
        vec3 refl=reflect(-viewDir,n);
        float strip=panel(refl.xy-vec2(.44,.55),vec2(.46,.065),.16);
        float grazing=1.-clamp(dot(n,viewDir),0.,1.);
        float rim=grazing*grazing*grazing;
        vec3 light=vec3(.43,.47,.56)+vec3(1.,.945,.84)*max(0.,dot(key,n));
        light+=vec3(.38,.43,.51)*max(0.,dot(n,vec3(.81,-.29,.50)));
        float back=max(0.,dot(n,vec3(.78,.47,-.40)));
        vec3 lit=albedo*light+vec3(1.,.94,.83)*spec*(.037+.23*gloss);
        lit+=vec3(.61,.74,.96)*(.15*rim+.21*back*back);
        lit+=vec3(.87,.93,1.)*(strip*.22*gloss*gloss+grazing*grazing*.065*(1.-gloss));
        if(uv.z>9.5) lit*=.85;
        gl_FragColor=vec4(lit*ao,1.);
        return;
    }
    vec3 color=vec3(.19,.21,.24);
    vec3 spec=vec3(.52,.61,.74);
    float gloss=.46;
    // Outside the artwork let the coating fade to dark enamel instead of
    // duplicating the central motif across the opposite texture seam.
    vec2 st=1.-abs(mod(uv.xy,2.)-1.);
    vec3 pigment=texture2D(paint,st).rgb;
    if(uv.z>2.5) {
        color=vec3(.89,.51,.099);
        spec=vec3(1.,.79,.36);
        gloss=.94;
    } else if(uv.z>1.5) {
        color=vec3(.34,.38,.44);
        spec=vec3(.79,.86,.98);
        gloss=.74;
    } else if(uv.z>.5) {
        float outside=length(uv.xy-clamp(uv.xy,0.,1.));
        float enamel=smoothstep(.0,.18,outside);
        color=mix(pigment,vec3(.155,.169,.185)+pigment*.025,enamel);
        gloss=polish;
        spec=mix(vec3(.39,.42,.46),color,.24+.26*polish);
    }
    float ao=.48+.52*lighting.x;
    float edge=smoothstep(.12,.78,lighting.y);
    // Keep wear attached to the object while orbiting. Include depth on end faces.
    vec2 pos=local.xy+local.z*vec2(.58,-.38);
    vec2 scuffUV=pos*vec2(.48,.85)+.5;
    float scars=texture2D(wearMap,scuffUV).r;
    float grit=texture2D(wearMap,fract(pos.yx*vec2(2.1,1.8)+.39)).r;
    float damage=.75*scars+.25*grit+.29*edge;
    float exposed=wear*smoothstep(.47-.34*wear,.79-.28*wear,damage);
    color=mix(color,vec3(dot(color,vec3(.30,.59,.11))),wear*.22);
    color=mix(color,vec3(.61,.625,.65),exposed*.88);
    gloss=mix(gloss,.32,wear*.52+exposed*.34);
    spec=mix(spec,vec3(.76,.8,.86),exposed);
    vec3 eye=normalize(vec3(-viewPos.xy*.32,1.));
    vec3 r=reflect(-eye,n);
    float facing=clamp(dot(n,eye),0.,1.);
    float fresnel=pow(1.-facing,3.);
    if(film>0. && uv.z>.5 && uv.z<1.5) {
        float phase=dot(r,vec3(2.4,1.9,1.4))+local.x*3.1+pigment.g*1.1;
        vec3 hue=.5+.5*cos(vec3(phase)+vec3(0.,2.094,4.189));
        color=mix(color,color*(.68+.54*hue)+.19*hue,film);
        spec+=film*hue*.42;
    }
    float key=max(0.,dot(n,normalize(vec3(-.44,.78,.62))));
    float bounce=max(0.,dot(n,normalize(vec3(.72,-.52,.41))));
    vec3 diffuse=color*(vec3(.45,.48,.54)+vec3(.91,.855,.79)*key+vec3(.23,.18,.13)*bounce);
    float blur=.39-.32*gloss;
    vec2 studio=r.xy+viewPos.xy*.18;
    float front=smoothstep(-.4,.15,r.z);
    float top=panel(studio-vec2(-.21,.68),vec2(.69,.103),blur);
    float right=panel(studio-vec2(.62,.11),vec2(.09,.62),blur);
    float floorLight=panel(studio-vec2(.05,-.65),vec2(.8,.055),blur);
    float rim=smoothstep(.33,.9,-r.z);
    vec3 reflected=(vec3(1.,.93,.84)*top+vec3(.72,.86,1.)*right*.74+
        vec3(.68,.77,.96)*floorLight*.48)*front;
    reflected+=vec3(.54,.65,.82)*rim*(.48+.38*n.y)+vec3(.25,.28,.33)*fresnel;
    reflected+=vec3(.085,.095,.115)*edge;
    vec3 lit=(diffuse+spec*reflected*(.45+.73*gloss))*ao;
    // Soft shoulder retains the color of bright enamels and polished metal.
    vec3 hot=max(lit-.81,0.);
    lit=min(lit,vec3(.81))+hot/(1.+hot*5.);
    if(eclipse>=0.0 && uv.z>0.5 && uv.z<1.5) {
        if(voidEye>.5) {
            float pulse=.5+.5*cos(12.56637*eclipse);
            float wave=.5+.5*cos(6.283185*(length((st-.5)*vec2(5.,1.))*1.6-eclipse*2.));
            float energy=smoothstep(.08,.6,pigment.b-pigment.g);
            lit+=vec3(.39,.08,.72)*energy*(.16+.75*wave*wave+.28*pulse);
            lit+=vec3(.46,.19,.53)*pulse*pigment.b*(1.-smoothstep(.0,.24,length(st-.5)));
        } else {
            vec3 stone=pigment;
            float veins=smoothstep(.04,.48,stone.r-stone.b);
            float pulse=.5+.5*cos(12.56637*eclipse);
            float distanceFromSun=length(vec2(local.x-.19,local.y-.15));
            float front=.5+.5*cos(6.283185*(distanceFromSun*2.8+stone.g*.21-eclipse*2.));
            float flow=front*front*front;
            vec3 fire=mix(vec3(1.,.31,.015),vec3(1.,.95,.49),flow);
            lit=mix(lit,fire,veins*(.3+.6*flow)) + veins*fire*(.18+.48*pulse+.44*flow);
            lit+=vec3(.21,.084,.012)*pulse*smoothstep(.12,1.,stone.r);
        }
    }
    if(held>.5) {
        vec3 contact=texture2D(contactMap,local.xy*vec2(.5,.8)+.5).rgb;
        float shade=mix(contact.g,local.z<0. ? contact.r : contact.b,min(1.,abs(local.z)/.088));
        lit*=1.-.78*shade;
    }
    gl_FragColor=vec4(lit,1.);
}
