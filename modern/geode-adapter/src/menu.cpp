#include <Geode/Geode.hpp>
#include <Geode/modify/MenuLayer.hpp>
#include <algorithm>
#include <string>
#include <vector>

using namespace geode::prelude;

namespace {
std::string modSummary() {
    std::vector<std::string> names;
    for (auto* mod : Loader::get()->getAllMods()) {
        if (mod) names.emplace_back(mod->getID().c_str());
    }
    std::sort(names.begin(), names.end());
    std::string message = "Backend: Geode (temporary)\nDiscovered mods: " + std::to_string(names.size());
    for (size_t i = 0; i < std::min<size_t>(names.size(), 6); ++i) {
        message += "\n - " + names[i];
    }
    if (names.size() > 6) message += "\n ...";
    return message;
}
}

class $modify(MuchoMenuLayer, MenuLayer) {
    bool init() {
        if (!MenuLayer::init()) return false;
        if (getChildByID("izkgmd.muchosdk-menu/native-menu")) return true;
        auto* label = CCLabelBMFont::create("MuchoSDK", "bigFont.fnt");
        if (!label) return true;
        label->setScale(0.45f);
        auto* button = CCMenuItemSpriteExtra::create(label, this, menu_selector(MuchoMenuLayer::openMucho));
        auto* menu = CCMenu::create();
        if (!button || !menu) return true;
        auto win = CCDirector::sharedDirector()->getWinSize();
        menu->setPosition({win.width - 46.f, 18.f});
        menu->setID("izkgmd.muchosdk-menu/native-menu");
        button->setID("izkgmd.muchosdk-menu/open");
        menu->addChild(button);
        addChild(menu, 100);
        log::info("MuchoSDK: native MenuLayer button attached");
        return true;
    }

    void openMucho(CCObject*) {
        auto content = modSummary();
        FLAlertLayer::create("MuchoSDK", content.c_str(), "Close")->show();
        log::info("MuchoSDK: native game popup opened");
    }
};
