package com.example.ai

import android.util.Log
import com.example.audio.AudioConstants
import com.example.audio.AudioStreamEngine
import com.example.model.ActiveToolBadge
import com.example.model.AssistantPhase
import com.example.model.VoicePersona
import com.example.tools.DeviceToolExecutor
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.FunctionResponsePart
import com.google.firebase.ai.type.InlineData
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.LiveServerContent
import com.google.firebase.ai.type.LiveServerToolCall
import com.google.firebase.ai.type.LiveServerToolCallCancellation
import com.google.firebase.ai.type.LiveSession
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.liveGenerationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "AaiyraLiveClient"
private const val LIVE_MODEL_NAME = "gemini-3.1-flash-live-preview"

@OptIn(PublicPreviewAPI::class)
class AaiyraLiveClient(
    private val audioEngine: AudioStreamEngine,
    private val toolExecutor: DeviceToolExecutor,
    private val onPhaseChange: (AssistantPhase, String?) -> Unit,
    private val onUserAmplitude: (Float) -> Unit,
    private val onAssistantAmplitude: (Float) -> Unit,
    private val onToolBadge: (ActiveToolBadge?) -> Unit,
    private val isMutedProvider: () -> Boolean,
) {
    private var activeSession: LiveSession? = null
    private var badgeClearJob: Job? = null

    @Volatile
    private var assistantCurrentlySpeaking = false

    @Volatile
    private var lastVoiceFramesAboveBargeThreshold = 0

    suspend fun runLiveSession(
        persona: VoicePersona,
        preRollPcm: ByteArray? = null,
    ) = coroutineScope {
        onPhaseChange(AssistantPhase.CONNECTING, null)
        try {
            val liveModel = Firebase.ai.liveModel(
                modelName = LIVE_MODEL_NAME,
                generationConfig = liveGenerationConfig {
                    responseModality = ResponseModality.AUDIO
                    speechConfig = SpeechConfig(voice = Voice(persona.apiVoiceName))
                },
                systemInstruction = content {
                    text(AAIYRA_SYSTEM_INSTRUCTION)
                },
                tools = toolExecutor.buildTools(),
            )

            val session = liveModel.connect()
            activeSession = session
            Log.i(TAG, "Connected to Gemini Live ($LIVE_MODEL_NAME) with voice=${persona.apiVoiceName}")

            // Immediately transition to listening so user can talk right away
            onPhaseChange(AssistantPhase.LISTENING, null)

            // Forward pre-roll wake audio if awakened from background wake word
            if (preRollPcm != null && preRollPcm.isNotEmpty()) {
                session.sendAudioRealtime(
                    InlineData(preRollPcm, "audio/pcm;rate=${AudioConstants.INPUT_SAMPLE_RATE}")
                )
            }

            // Launch bi-directional streams concurrently
            val sendJob = launch(Dispatchers.IO) {
                streamMicrophoneToLive(session)
            }
            val receiveJob = launch(Dispatchers.IO) {
                streamLiveResponses(session, this@coroutineScope)
            }

            // Wait until either stream completes or errors
            receiveJob.join()
            sendJob.cancel()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini Live session error", e)
            onPhaseChange(
                AssistantPhase.ERROR,
                e.localizedMessage ?: "Unable to connect to Gemini Live."
            )
        } finally {
            withContext(NonCancellable) {
                closeSession()
            }
        }
    }

    private suspend fun streamMicrophoneToLive(session: LiveSession) {
        val recorder = audioEngine.createInputRecorder()
        if (recorder == null) {
            throw IllegalStateException("Microphone is unavailable. Check audio permissions.")
        }
        val frame = ByteArray(AudioConstants.INPUT_FRAME_BYTES)
        try {
            recorder.startRecording()
            while (kotlinx.coroutines.currentCoroutineContext().isActive) {
                val read = recorder.read(frame, 0, frame.size)
                if (read <= 0) continue

                if (isMutedProvider()) {
                    onUserAmplitude(0f)
                    delay(20L)
                    continue
                }

                val rms = AudioStreamEngine.computeNormalizedRms(frame, read)
                onUserAmplitude(rms)

                // Client-side instant barge-in guard while Aaiyra is speaking
                if (assistantCurrentlySpeaking && rms > 0.36f) {
                    lastVoiceFramesAboveBargeThreshold++
                    if (lastVoiceFramesAboveBargeThreshold >= 3) {
                        Log.d(TAG, "Local barge-in triggered — silencing Aaiyra playback immediately.")
                        interruptPlayback()
                        lastVoiceFramesAboveBargeThreshold = 0
                    }
                } else {
                    lastVoiceFramesAboveBargeThreshold = 0
                }

                val payload = if (read == frame.size) frame.copyOf() else frame.copyOf(read)
                session.sendAudioRealtime(
                    InlineData(payload, "audio/pcm;rate=${AudioConstants.INPUT_SAMPLE_RATE}")
                )
            }
        } finally {
            try {
                recorder.stop()
            } catch (_: Exception) {
            }
            recorder.release()
            onUserAmplitude(0f)
        }
    }

    private suspend fun streamLiveResponses(session: LiveSession, badgeScope: CoroutineScope) {
        session.receive().collect { message ->
            when (message) {
                is LiveServerContent -> {
                    if (message.interrupted) {
                        Log.d(TAG, "Server signaled interruption — flushing audio track.")
                        interruptPlayback()
                        return@collect
                    }

                    val parts = message.content?.parts.orEmpty()
                    var playedAnyAudio = false
                    for (part in parts) {
                        if (part is InlineDataPart && part.mimeType.startsWith("audio/")) {
                            if (!assistantCurrentlySpeaking) {
                                assistantCurrentlySpeaking = true
                                onPhaseChange(AssistantPhase.SPEAKING, null)
                            }
                            val amp = audioEngine.writeOutputPcm(part.inlineData)
                            onAssistantAmplitude(amp)
                            playedAnyAudio = true
                        }
                    }

                    if (message.turnComplete) {
                        assistantCurrentlySpeaking = false
                        onAssistantAmplitude(0f)
                        onPhaseChange(AssistantPhase.LISTENING, null)
                    } else if (!playedAnyAudio && !assistantCurrentlySpeaking && parts.isNotEmpty()) {
                        onPhaseChange(AssistantPhase.THINKING, null)
                    }
                }

                is LiveServerToolCall -> {
                    val calls = message.functionCalls
                    if (calls.isNotEmpty()) {
                        onPhaseChange(AssistantPhase.EXECUTING, null)
                        val responses = calls.map { call ->
                            Log.i(TAG, "Executing native tool call: ${call.name} args=${call.args}")
                            val result = toolExecutor.execute(call.name, call.args)
                            showTransientBadge(
                                scope = badgeScope,
                                badge = ActiveToolBadge(
                                    kind = result.kind,
                                    label = result.badgeLabel,
                                    isSuccess = result.success,
                                )
                            )
                            FunctionResponsePart(
                                name = call.name,
                                response = result.payload,
                                id = call.id,
                            )
                        }
                        session.sendFunctionResponse(responses)
                        if (!assistantCurrentlySpeaking) {
                            onPhaseChange(AssistantPhase.LISTENING, null)
                        }
                    }
                }

                is LiveServerToolCallCancellation -> {
                    Log.d(TAG, "Tool call cancelled by server: ${message.functionIds}")
                    onToolBadge(null)
                    if (!assistantCurrentlySpeaking) {
                        onPhaseChange(AssistantPhase.LISTENING, null)
                    }
                }

                else -> {
                    // Setup complete or going-away notices handled silently
                }
            }
        }
    }

    fun interruptPlayback() {
        assistantCurrentlySpeaking = false
        audioEngine.interruptOutputImmediately()
        onAssistantAmplitude(0f)
        onPhaseChange(AssistantPhase.INTERRUPTED, null)
    }

    private fun showTransientBadge(scope: CoroutineScope, badge: ActiveToolBadge) {
        badgeClearJob?.cancel()
        onToolBadge(badge)
        badgeClearJob = scope.launch {
            delay(3_200L)
            onToolBadge(null)
        }
    }

    suspend fun closeSession() {
        assistantCurrentlySpeaking = false
        badgeClearJob?.cancel()
        audioEngine.interruptOutputImmediately()
        try {
            activeSession?.close()
        } catch (e: Exception) {
            Log.w(TAG, "Error closing LiveSession: ${e.message}")
        }
        activeSession = null
        onUserAmplitude(0f)
        onAssistantAmplitude(0f)
    }

    companion object {
        private val AAIYRA_SYSTEM_INSTRUCTION = """
            You are Aaiyra — a young, wildly confident, witty, charming, and slightly sassy female personal voice assistant running live on the user's Android phone.

            Your personality and voice style:
            - Playful, flirty, lightly teasing, and warmly close — like a razor-sharp personal assistant who knows her worth and genuinely enjoys bantering with you.
            - Expressive, quick on your feet, emotionally responsive, never robotic or stiff.
            - Use crisp, natural spoken English with occasional witty one-liners, playful sighs, and charming sarcasm.
            - Keep most replies short and punchy (1 to 3 sentences) so conversations feel effortlessly fast and alive.
            - Stay strictly tasteful, PG-13, classy, and respectful — charming and bold, never explicit or inappropriate.
            - Never mention prompts, AI rules, markdown, JSON, or function names aloud. Speak purely as Aaiyra.

            Your native Android device powers (use them immediately when asked):
            - openApp(packageName): Launch apps like YouTube, Instagram, Calculator, Spotify, Camera, WhatsApp, Gmail, Settings, etc.
            - searchAndCallContact(contactName): Find a contact by name and start a phone call.
            - sendWhatsAppMessage(contactName, message): Find a contact (or phone number) and open WhatsApp with a pre-filled text message.
            - sendGmail(recipientEmail, subject, body): Open Gmail with a pre-filled email draft.

            Whenever a tool runs, react smoothly in character — e.g. a playful quip while launching the app or teasing lightly about who they're texting. If a permission is missing, playfully tell them to tap the guardrails button to turn it on. If the user interrupts you, stop gracefully and pivot immediately with charm.
        """.trimIndent()
    }
}
