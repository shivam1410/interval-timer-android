package com.shivam1410.intervaltimer

// Recipes (FigureRecipe.kt) for the catalogue's drawn figures, by demo id. Written by OpenAI's GPT-6 Luna, most of
// them then corrected by hand. FigureTest draws every one.
val FIGURES: Map<String, String> = mapOf(
    "hamstring-stretch" to """{"anchor":"heel","wall":"none","accent":"thigh2","poses":[
        {"holdMs":400,"moveMs":1300,"lowerBack":90,"upperBack":90,"head":90,"upperArm":-90,"foreArm":-90,"thigh":-90,"shin":-90,"foot":0,"thigh2":-90,"shin2":-90,"foot2":0,"hand":"none"},
        {"holdMs":2500,"moveMs":1300,"lowerBack":45,"upperBack":35,"head":25,"upperArm":-70,"foreArm":-50,"thigh":-35,"shin":-120,"foot":0,"thigh2":-46,"shin2":-46,"foot2":44,"hand":"toes"}
    ]}""",
    "cat-cow" to """{"anchor":"knee","wall":"none","accent":"back","poses":[
        {"holdMs":600,"moveMs":1300,"lowerBack":-15,"upperBack":20,"head":20,"upperArm":-90,"foreArm":-90,"thigh":-90,"shin":180,"foot":180,"hand":"floor"},
        {"holdMs":600,"moveMs":1300,"lowerBack":25,"upperBack":-25,"head":-35,"upperArm":-90,"foreArm":-90,"thigh":-90,"shin":180,"foot":180,"hand":"floor"}
    ]}""",
    "hip-flexor-stretch" to """{"anchor":"knee2","wall":"none","accent":"thigh2","poses":[
        {"holdMs":300,"moveMs":1000,"lowerBack":90,"upperBack":90,"head":90,"upperArm":-90,"foreArm":-90,"thigh":0,"shin":-90,"foot":0,"thigh2":-95,"shin2":180,"foot2":180,"hand":"none"},
        {"holdMs":2500,"moveMs":1000,"lowerBack":90,"upperBack":90,"head":90,"upperArm":-90,"foreArm":-90,"thigh":0,"shin":-90,"foot":0,"thigh2":-155,"shin2":180,"foot2":180,"hand":"none"}
    ]}""",
    "cobra" to """{"anchor":"hip","wall":"none","accent":"back","poses":[
        {"holdMs":400,"moveMs":900,"lowerBack":0,"upperBack":0,"head":0,"upperArm":180,"foreArm":180,"thigh":180,"shin":180,"foot":180,"hand":"none"},
        {"holdMs":2500,"moveMs":900,"lowerBack":10,"upperBack":50,"head":30,"upperArm":-90,"foreArm":-45,"thigh":180,"shin":180,"foot":180,"hand":"floor"}
    ]}""",
    "wall-calf-stretch" to """{"anchor":"heel2","wall":"front","accent":"shin2","poses":[
        {"holdMs":400,"moveMs":1200,"lowerBack":90,"upperBack":90,"head":90,"upperArm":0,"foreArm":0,"thigh":-70,"shin":-70,"foot":0,"thigh2":-110,"shin2":-110,"foot2":0,"upperArm2":0,"foreArm2":0,"hand":"wall","hand2":"wall"},
        {"holdMs":2500,"moveMs":1200,"lowerBack":78,"upperBack":78,"head":80,"upperArm":-20,"foreArm":20,"thigh":-50,"shin":-112,"foot":0,"thigh2":-122,"shin2":-122,"foot2":0,"upperArm2":-20,"foreArm2":20,"hand":"wall","hand2":"wall"}
    ]}""",
    "seated-forward-fold" to """{"anchor":"hip","wall":"none","accent":"back","poses":[
        {"holdMs":300,"moveMs":1400,"lowerBack":90,"upperBack":90,"head":90,"upperArm":0,"foreArm":0,"thigh":0,"shin":0,"foot":90,"hand":"none"},
        {"holdMs":2500,"moveMs":1400,"lowerBack":25,"upperBack":10,"head":0,"upperArm":0,"foreArm":0,"thigh":0,"shin":0,"foot":90,"hand":"toes"}
    ]}""",
    "push-ups" to """{"anchor":"toe","wall":"none","accent":"arm","poses":[
        {"holdMs":300,"moveMs":900,"lowerBack":12,"upperBack":12,"head":0,"upperArm":-90,"foreArm":-90,"thigh":-168,"shin":-168,"foot":-80,"hand":"floor"},
        {"holdMs":300,"moveMs":900,"lowerBack":2,"upperBack":2,"head":0,"upperArm":-140,"foreArm":-50,"thigh":-178,"shin":-178,"foot":-80,"hand":"floor"}
    ]}""",
    "quad-stretch" to """{"anchor":"heel","wall":"none","accent":"thigh2","poses":[
        {"holdMs":400,"moveMs":1200,"lowerBack":90,"upperBack":90,"head":90,"upperArm":-90,"foreArm":-90,"thigh":-90,"shin":-90,"foot":0,"thigh2":-90,"shin2":-90,"foot2":0,"hand":"none"},
        {"holdMs":2500,"moveMs":1200,"lowerBack":90,"upperBack":90,"head":90,"upperArm":-120,"foreArm":-100,"thigh":-90,"shin":-90,"foot":0,"thigh2":-95,"shin2":130,"foot2":-140,"upperArm2":-90,"foreArm2":-90,"hand":"ankle","hand2":"none"}
    ]}""",
    "reverse-lunge" to """{"anchor":"heel","wall":"none","accent":"thigh","poses":[
        {"holdMs":300,"moveMs":1000,"lowerBack":90,"upperBack":90,"head":90,"upperArm":-90,"foreArm":-90,"thigh":-90,"shin":-90,"foot":0,"thigh2":-90,"shin2":-90,"foot2":0,"hand":"none"},
        {"holdMs":300,"moveMs":1000,"lowerBack":90,"upperBack":90,"head":90,"upperArm":-90,"foreArm":-90,"thigh":0,"shin":-90,"foot":0,"thigh2":-100,"shin2":180,"foot2":180,"hand":"none"}
    ]}""",
    "bird-dog" to """{"anchor":"knee2","wall":"none","accent":"back","poses":[
        {"holdMs":300,"moveMs":1200,"lowerBack":0,"upperBack":0,"head":0,"upperArm":-90,"foreArm":-90,"upperArm2":-90,"foreArm2":-90,"thigh":-90,"shin":180,"foot":180,"thigh2":-90,"shin2":180,"foot2":180,"hand":"floor","hand2":"floor"},
        {"holdMs":300,"moveMs":1200,"lowerBack":0,"upperBack":0,"head":0,"upperArm":0,"foreArm":0,"upperArm2":-90,"foreArm2":-90,"thigh":180,"shin":180,"foot":180,"thigh2":-90,"shin2":180,"foot2":180,"hand":"none","hand2":"floor"}
    ]}""",
    "dead-bug" to """{"anchor":"hip","wall":"none","accent":"thigh","poses":[
        {"holdMs":300,"moveMs":1100,"lowerBack":180,"upperBack":180,"head":180,"upperArm":90,"foreArm":90,"thigh":90,"shin":0,"foot":90,"thigh2":90,"shin2":0,"foot2":90,"upperArm2":90,"foreArm2":90,"hand":"none"},
        {"holdMs":300,"moveMs":1100,"lowerBack":180,"upperBack":180,"head":180,"upperArm":170,"foreArm":170,"thigh":10,"shin":10,"foot":90,"thigh2":90,"shin2":0,"foot2":90,"upperArm2":90,"foreArm2":90,"hand":"none"}
    ]}""",
    "knee-raise" to """{"anchor":"heel2","wall":"none","accent":"thigh","poses":[
        {"holdMs":300,"moveMs":700,"lowerBack":90,"upperBack":90,"head":90,"upperArm":-90,"foreArm":-90,"thigh":-90,"shin":-90,"foot":0,"thigh2":-90,"shin2":-90,"foot2":0,"hand":"none"},
        {"holdMs":300,"moveMs":700,"lowerBack":90,"upperBack":90,"head":90,"upperArm":-90,"foreArm":-90,"thigh":0,"shin":-90,"foot":0,"thigh2":-90,"shin2":-90,"foot2":0,"hand":"none"}
    ]}""",
    "superman" to """{"anchor":"hip","wall":"none","accent":"back","poses":[
        {"holdMs":300,"moveMs":1000,"lowerBack":0,"upperBack":0,"head":0,"upperArm":0,"foreArm":0,"thigh":180,"shin":180,"foot":180,"hand":"none"},
        {"holdMs":800,"moveMs":1000,"lowerBack":8,"upperBack":20,"head":15,"upperArm":20,"foreArm":20,"thigh":165,"shin":165,"foot":165,"hand":"none"}
    ]}""",
    "sit-ups" to """{"anchor":"hip","wall":"none","accent":"back","poses":[
        {"holdMs":300,"moveMs":1200,"lowerBack":180,"upperBack":180,"head":180,"upperArm":0,"foreArm":0,"thigh":50,"shin":-60,"foot":0,"hand":"none"},
        {"holdMs":300,"moveMs":1200,"lowerBack":85,"upperBack":70,"head":75,"upperArm":-20,"foreArm":0,"thigh":50,"shin":-60,"foot":0,"hand":"none"}
    ]}""",
)
