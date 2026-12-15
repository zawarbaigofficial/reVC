//
// JNI bridge for the on-screen virtual gamepad (TouchControlsView.java).
// Just stores whatever the UI thread last reported; CaptureTouchPad() in
// skel/sdl2/sdl2.cpp reads it once per frame on the game thread.
//

#if defined ANDROID

#include <jni.h>
#include "AndroidMain.h"
#include "TouchControls.h"
#include "ModelIndices.h"
#include "Frontend.h"
#include "PlayerPed.h"
#include "PlayerInfo.h"
#include "CutsceneMgr.h"
#include "General.h"
#include "Ped.h"
#include "Fluff.h"

TouchPadState g_TouchState = {};

// Keep in sync with TouchControlsView.BTN_* constants.
enum {
	BTN_CIRCLE = 0,
	BTN_CROSS,
	BTN_SQUARE,
	BTN_TRIANGLE,
	BTN_L1,
	BTN_R1,
	BTN_L2,
	BTN_R2,
	BTN_SELECT,
	BTN_START,
	BTN_L3,
	BTN_R3,
	BTN_DPAD_UP,
	BTN_DPAD_DOWN,
	BTN_DPAD_LEFT,
	BTN_DPAD_RIGHT,
};

// Cheat menu (see CHEAT_NAMES in TouchControlsView.java). These are the same
// functions the PC cheat strings call from CPad::AddToPCCheatString(), so no
// keyboard events are simulated and the order here must match the Java list.
extern void HealthCheat();
extern void ArmourCheat();
extern void WeaponCheat1();
extern void WeaponCheat2();
extern void WeaponCheat3();
extern void WeaponsForAllCheat();
extern void WantedLevelDownCheat();
extern void WantedLevelUpCheat();
extern void VehicleCheat(int model);
extern void BlowUpCarsCheat();
extern void SunnyWeatherCheat();
extern void ExtraSunnyWeatherCheat();
extern void CloudyWeatherCheat();
extern void RainyWeatherCheat();
extern void FoggyWeatherCheat();
extern void FastWeatherCheat();
extern void FastTimeCheat();
extern void SlowTimeCheat();
extern void ChittyChittyBangBangCheat();
extern void StrongGripCheat();
extern void DoChicksWithGunsCheat();
extern void SuicideCheat();
extern void MoneyCheat();
extern void TrafficLightsCheat();
extern void MadCarsCheat();
extern void PinkCarsCheat();
extern void BlackCarsCheat();
extern void OnlyRenderWheelsCheat();
extern void DoShowChaseStatCheat();
extern void ChangePlayerCheat();
extern void MayhemCheat();
extern void EverybodyAttacksPlayerCheat();
extern void PickUpChicksCheat();
extern void SpecialCarCheats();
extern void FlyingFishCheat();
extern void FannyMagnetCheat();
extern void BackToTheFuture();
extern void NoSeaBedCheat();
extern void RenderWaterLayersCheat();
extern void KangarooCheat();
extern void AllCarsHeliCheat();
extern void WallClimbingCheat();
extern void ChangePlayerModel(const char*);

JAVA_WRAPPER Java_com_revc_game_TouchControlsView_nativeApplyCheat(JNIEnv *env, jobject obj, jint cheat)
{
	switch (cheat) {
		case 0:  HealthCheat(); break;
		case 1:  ArmourCheat(); break;
		case 2:  WeaponCheat1(); break;
		case 3:  WeaponCheat2(); break;
		case 4:  WeaponCheat3(); break;
		case 5:  WeaponsForAllCheat(); break;
		case 6:  WantedLevelDownCheat(); break;
		case 7:  WantedLevelUpCheat(); break;
		case 8:  VehicleCheat(MI_RHINO); break;
		case 9:  BlowUpCarsCheat(); break;
		case 10: SunnyWeatherCheat(); break;
		case 11: ExtraSunnyWeatherCheat(); break;
		case 12: CloudyWeatherCheat(); break;
		case 13: RainyWeatherCheat(); break;
		case 14: FoggyWeatherCheat(); break;
		case 15: FastWeatherCheat(); break;
		case 16: FastTimeCheat(); break;
		case 17: SlowTimeCheat(); break;
		case 18: ChittyChittyBangBangCheat(); break;
		case 19: StrongGripCheat(); break;
		case 20: DoChicksWithGunsCheat(); break;
		case 21: SuicideCheat(); break;
		case 22: MoneyCheat(); break;
		case 23: VehicleCheat(MI_BLOODRA); break;
		case 24: VehicleCheat(MI_ROMERO); break;
		case 25: VehicleCheat(MI_LOVEFIST); break;
		case 26: VehicleCheat(MI_TRASH); break;
		case 27: VehicleCheat(MI_BLOODRB); break;
		case 28: VehicleCheat(MI_SABRETUR); break;
		case 29: VehicleCheat(MI_CADDY); break;
		case 30: VehicleCheat(MI_HOTRINA); break;
		case 31: VehicleCheat(MI_HOTRINB); break;
		case 32: TrafficLightsCheat(); break;
		case 33: MadCarsCheat(); break;
		case 34: PinkCarsCheat(); break;
		case 35: BlackCarsCheat(); break;
		case 36: OnlyRenderWheelsCheat(); break;
		case 37: DoShowChaseStatCheat(); break;
		case 38: ChangePlayerCheat(); break;
		case 39: MayhemCheat(); break;
		case 40: EverybodyAttacksPlayerCheat(); break;
		case 41: PickUpChicksCheat(); break;
		case 42: SpecialCarCheats(); break;
		case 43: FlyingFishCheat(); break;
		case 44: FannyMagnetCheat(); break;
		case 45: BackToTheFuture(); break;
		case 46: NoSeaBedCheat(); break;
		case 47: RenderWaterLayersCheat(); break;
		case 48: KangarooCheat(); break;
		case 49: AllCarsHeliCheat(); break;
		case 50: WallClimbingCheat(); break;
		case 51: CSmokeTrails::CigOn = !CSmokeTrails::CigOn; break;
		case 52: gfTommyFatness = 0.26f; break;
		case 53: gfTommyFatness = -0.3f; break;
		case 54: ChangePlayerModel("igbuddy"); break;
		case 55: ChangePlayerModel("igcandy"); break;
		case 56: ChangePlayerModel("igken"); break;
		case 57: ChangePlayerModel("ighlary"); break;
		case 58: ChangePlayerModel("igjezz"); break;
		case 59: ChangePlayerModel("igphil"); break;
		case 60: ChangePlayerModel("igsonny"); break;
		case 61: ChangePlayerModel("igmerc"); break;
		case 62: ChangePlayerModel("igdick"); break;
		case 63: ChangePlayerModel("igdiaz"); break;
		default: break;
	}
}

JAVA_WRAPPER Java_com_revc_game_TouchControlsView_nativeSetStick(JNIEnv *env, jobject obj, jint stick, jfloat x, jfloat y)
{
	if (stick == 0) {
		g_TouchState.leftX = x;
		g_TouchState.leftY = y;
	} else {
		g_TouchState.rightX = x;
		g_TouchState.rightY = y;
	}
}

JAVA_WRAPPER Java_com_revc_game_TouchControlsView_nativeSetMenuMouse(JNIEnv *env, jobject obj, jfloat x, jfloat y, jboolean down)
{
	g_TouchState.menuMouseX = x;
	g_TouchState.menuMouseY = y;
	g_TouchState.menuMouseDown = down;
}

JAVA_WRAPPER Java_com_revc_game_TouchControlsView_nativeSetButton(JNIEnv *env, jobject obj, jint button, jboolean pressed)
{
	switch (button) {
		case BTN_CIRCLE:      g_TouchState.circle = pressed; break;
		case BTN_CROSS:       g_TouchState.cross = pressed; break;
		case BTN_SQUARE:      g_TouchState.square = pressed; break;
		case BTN_TRIANGLE:    g_TouchState.triangle = pressed; break;
		case BTN_L1:          g_TouchState.leftShoulder1 = pressed; break;
		case BTN_R1:          g_TouchState.rightShoulder1 = pressed; break;
		case BTN_L2:          g_TouchState.leftShoulder2 = pressed; break;
		case BTN_R2:          g_TouchState.rightShoulder2 = pressed; break;
		case BTN_SELECT:      g_TouchState.select = pressed; break;
		case BTN_START:       g_TouchState.start = pressed; break;
		case BTN_L3:          g_TouchState.leftStickClick = pressed; break;
		case BTN_R3:          g_TouchState.rightStickClick = pressed; break;
		case BTN_DPAD_UP:     g_TouchState.dpadUp = pressed; break;
		case BTN_DPAD_DOWN:   g_TouchState.dpadDown = pressed; break;
		case BTN_DPAD_LEFT:   g_TouchState.dpadLeft = pressed; break;
		case BTN_DPAD_RIGHT:  g_TouchState.dpadRight = pressed; break;
		default: break;
	}
}

// The SALTAR button calls this directly instead of simulating a Cross press.
// CCutsceneMgr::Update()'s own skip check additionally requires
// TheCamera.Cams[...].Mode == CCam::MODE_FLYBY and ms_cutsceneLoadStatus ==
// CUTSCENE_LOADING_0 to even look at input that frame, on top of routing
// through CPad's OldState/NewState edge detection -- too many ways for a
// synthetic press to land on the wrong frame and be missed. Call the actual
// skip function ourselves; the only thing worth preserving from that check
// is not skipping the finale, which is deliberately not skippable.
extern "C" JNIEXPORT void JNICALL
Java_com_revc_game_TouchControlsView_nativeSkipCutscene(JNIEnv *env, jobject obj)
{
	if (!CCutsceneMgr::IsRunning())
		return;
	if (!CGeneral::faststricmp(CCutsceneMgr::GetCutsceneName(), "finale"))
		return; // faststricmp returns false when the strings match

	CCutsceneMgr::FinishCutscene();
}

// 0 = frontend/menu, 1 = on foot, 2 = in a vehicle, 3 = cutscene playing.
// Polled from Java on a timer to decide which touch layout to show.
extern "C" JNIEXPORT jint JNICALL
Java_com_revc_game_TouchControlsView_nativeGetGameContext(JNIEnv *env, jobject obj)
{
	if (FrontEndMenuManager.GetIsMenuActive())
		return 0;

	// Cutscenes take control away from the player entirely; showing movement/
	// action buttons during one is just confusing. CCutsceneMgr::Update()
	// already skips on CPad::GetPad(0)->GetCrossJustDown() (or Start during
	// the intro) -- we just need a big, obvious button wired to the same
	// Cross press.
	if (CCutsceneMgr::IsRunning())
		return 3;

	CPlayerPed *player = FindPlayerPed();
	if (player != nullptr && player->InVehicle())
		return 2;

	return 1;
}

#endif
