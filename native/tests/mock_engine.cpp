// Synthetic fixture; no game assets or proprietary code.
namespace cocos2d {
class CCDirector { public: static CCDirector* sharedDirector(); };
CCDirector* CCDirector::sharedDirector(){ static CCDirector d; return &d; }
class CCNode { public: static CCNode* create(); void addChild(CCNode*); };
CCNode* CCNode::create(){ return nullptr; }
void CCNode::addChild(CCNode*){}
class CCScene { public: static CCScene* create(); };
CCScene* CCScene::create(){ return nullptr; }
}
