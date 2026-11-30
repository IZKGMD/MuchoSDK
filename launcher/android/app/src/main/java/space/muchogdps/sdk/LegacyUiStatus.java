package space.muchogdps.sdk;

/** Mirrors the stable ARMv7 bind error IDs in legacy_menu.c. */
final class LegacyUiStatus {
    private static final String[] SYMBOLS={
        "_ZN7cocos2d10CCDirector14sharedDirectorEv",
        "_ZN7cocos2d10CCDirector10getWinSizeEv",
        "_ZN7cocos2d6CCNode11getChildrenEv",
        "_ZNK7cocos2d7CCArray5countEv",
        "_ZN7cocos2d7CCArray13objectAtIndexEj",
        "_ZN7cocos2d6CCNode13getChildByTagEi",
        "_ZN7cocos2d13CCLabelBMFont6createEPKcS2_",
        "_ZN7cocos2d15CCMenuItemLabel6createEPNS_6CCNodeEPNS_8CCObjectEMS3_FvS4_E",
        "_ZN7cocos2d6CCMenu6createEv",
        "_ZN7cocos2d6CCMenu8addChildEPNS_6CCNodeE",
        "_ZN7cocos2d6CCNode8setScaleEf",
        "_ZN7cocos2d6CCNode11setPositionEff",
        "_ZN7cocos2d6CCNode8addChildEPS0_ii",
        "_ZN7cocos2d12CCLayerColor6createERKNS_10_ccColor4BEff",
        "_ZN7cocos2d6CCNode16removeChildByTagEib",
        "_ZN7cocos2d6CCMenu9isEnabledEv",
        "_ZN7cocos2d6CCMenu10setEnabledEb",
        "_ZTVN7cocos2d7CCSceneE",
        "_ZTV9MenuLayer",
        "_ZTVN7cocos2d6CCMenuE"
    };
    static String describe(int code) {
        if(code==-100)return "Engine handle unavailable: dlopen(libcocos2dcpp.so, RTLD_NOLOAD)";
        int index=-code-101;
        if(index>=0&&index<SYMBOLS.length)return "Unresolved engine symbol "+SYMBOLS[index]+" (status "+code+")";
        if(code==-2)return "Could not construct menu button";
        if(code==-3)return "Could not construct panel";
        return "Native UI status "+code;
    }
}
