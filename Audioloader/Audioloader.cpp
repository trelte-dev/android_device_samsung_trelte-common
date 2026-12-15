/*
 * For some inexplicable reason, after booting there is no in-call audio,
 * either incoming or outgoing. There is no apparent reason for this as  all 
 * devices are unmuted and have audible volumes set. 
 *
 * Curiously, the DTMF tones on the dialer keypad itself seem to activate the
 * in-call audio. This little app simply duplicates this using a very short 
 * duration DTMF tone at low volume.
 *
 * This ugly hack activates in-call voice audio.
 *
 */

#include <unistd.h>

#include "media/ToneGenerator.h"

using android::ToneGenerator;

int main(int argc, char *argv[])
{

	(void)argc; (void)argv;

	android::sp<ToneGenerator> pToneGenerator = android::sp<ToneGenerator>::make(AUDIO_STREAM_DTMF, 0.01, false);

	if (pToneGenerator.get() != NULL) 
	{

		pToneGenerator->startTone(ToneGenerator::TONE_DTMF_1, 1);
		// Let the AudioTrack thread play the tone before tearing it down,
		// otherwise it locks an already destroyed mutex and aborts.
		usleep(200 * 1000);
		pToneGenerator->stopTone();
		usleep(50 * 1000);
		pToneGenerator.clear();

	}

	return 0;
}
