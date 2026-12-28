/*
 * Copyright 2024 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
#include <android/log.h>
#include <jni.h>

#include <cstdlib>
#include <cstring>

#include "mpeghdecoder.h"

#define LOG_TAG "mpeghdec_jni"
#define LOGW(...) ((void)__android_log_print(ANDROID_LOG_WARN, LOG_TAG, __VA_ARGS__))

#define DECODER_FUNC(RETURN_TYPE, NAME, ...)                          \
  extern "C" {                                                        \
  JNIEXPORT RETURN_TYPE                                               \
      Java_com_rajatxo_coral_mpegh_MpeghDecoderJni_##NAME(            \
          JNIEnv *env, jobject obj, ##__VA_ARGS__);                   \
  }                                                                   \
  JNIEXPORT RETURN_TYPE                                               \
      Java_com_rajatxo_coral_mpegh_MpeghDecoderJni_##NAME(            \
          JNIEnv *env, jobject obj, ##__VA_ARGS__)

#define EXCEPTION_PATH "com/rajatxo/coral/mpegh/MpeghDecoderException"

#define MAX_NUM_FRAMES (6)
#define MAX_FRAME_LENGTH (3072)
#define MAX_NUM_CHANNELS (24)
#define BYTES_PER_SAMPLE (2)
#define MAX_OUTBUF_SIZE_SAMPLES \
  (MAX_NUM_FRAMES * MAX_FRAME_LENGTH * MAX_NUM_CHANNELS)

typedef struct DECODER_CONTEXT {
  int32_t outSampleRate;
  int32_t outNumChannels;
  int64_t outPts;
  HANDLE_MPEGH_DECODER_CONTEXT handle;
  int32_t samples[MAX_OUTBUF_SIZE_SAMPLES];
} DECODER_CONTEXT;

static void throwDecoderException(JNIEnv *env, const char *message) {
  jclass exClass = env->FindClass(EXCEPTION_PATH);
  if (exClass != nullptr) {
    env->ThrowNew(exClass, message);
  }
}

static jfieldID getHandleFieldID(JNIEnv *env, jobject obj) {
  jclass cls = env->GetObjectClass(obj);
  return env->GetFieldID(cls, "decoderHandle", "J");
}

static void setContext(JNIEnv *env, jobject obj, DECODER_CONTEXT *ctx) {
  jfieldID fid = getHandleFieldID(env, obj);
  env->SetLongField(obj, fid, (jlong)ctx);
}

static DECODER_CONTEXT *getContext(JNIEnv *env, jobject obj) {
  jfieldID fid = getHandleFieldID(env, obj);
  return (DECODER_CONTEXT *)env->GetLongField(obj, fid);
}

DECODER_FUNC(void, init, jint cicpIndex, jbyteArray mhaConfig, jint mhaConfigLength) {
  auto *ctx = (DECODER_CONTEXT *)calloc(1, sizeof(DECODER_CONTEXT));
  if (ctx == nullptr) {
    throwDecoderException(env, "cannot create DECODER_CONTEXT");
    return;
  }

  ctx->handle = mpeghdecoder_init(cicpIndex);
  if (ctx->handle == nullptr) {
    free(ctx);
    throwDecoderException(env, "Cannot create mpeghdecoder");
    return;
  }

  if (mhaConfigLength > 0) {
    auto *cData = (jbyte *)calloc(mhaConfigLength, sizeof(jbyte));
    if (cData == nullptr) {
      mpeghdecoder_destroy(ctx->handle);
      free(ctx);
      throwDecoderException(env, "Cannot allocate MHA config");
      return;
    }
    env->GetByteArrayRegion(mhaConfig, 0, mhaConfigLength, cData);
    MPEGH_DECODER_ERROR result = mpeghdecoder_setMhaConfig(
        ctx->handle, (const uint8_t *)cData, (uint32_t)mhaConfigLength);
    free(cData);
    if (result != MPEGH_DEC_OK) {
      mpeghdecoder_destroy(ctx->handle);
      free(ctx);
      throwDecoderException(env, "Cannot set MHA config");
      return;
    }
  }

  setContext(env, obj, ctx);
}

DECODER_FUNC(void, destroy) {
  DECODER_CONTEXT *ctx = getContext(env, obj);
  if (ctx == nullptr) return;
  setContext(env, obj, nullptr);
  mpeghdecoder_destroy(ctx->handle);
  free(ctx);
}

DECODER_FUNC(void, process, jobject inputBuffer, jint inputLength, jlong timestampUs) {
  DECODER_CONTEXT *ctx = getContext(env, obj);
  auto *inData = (const uint8_t *)env->GetDirectBufferAddress(inputBuffer);
  if (inData == nullptr || inputLength <= 0) return;

  MPEGH_DECODER_ERROR result = mpeghdecoder_process(
      ctx->handle, inData, (uint32_t)inputLength, (uint64_t)timestampUs * 1000);
  if (result != MPEGH_DEC_OK) {
    LOGW("Unable to feed new data with return value = %d", result);
    throwDecoderException(env, "Unable to feed new data!");
  }
}

DECODER_FUNC(jint, getSamples, jobject buffer, jint writePos) {
  DECODER_CONTEXT *ctx = getContext(env, obj);
  auto *outData = (uint8_t *)env->GetDirectBufferAddress(buffer);
  if (outData == nullptr) {
    throwDecoderException(env, "not possible to get direct byte buffer!");
    return 0;
  }

  MPEGH_DECODER_OUTPUT_INFO outInfo;
  memset(&outInfo, 0, sizeof(outInfo));
  MPEGH_DECODER_ERROR result =
      mpeghdecoder_getSamples(ctx->handle, ctx->samples, MAX_OUTBUF_SIZE_SAMPLES, &outInfo);

  if (result != MPEGH_DEC_OK) {
    ctx->outSampleRate = -1;
    ctx->outNumChannels = -1;
    ctx->outPts = -1;
    return 0;
  }

  int sampleCount = outInfo.numSamplesPerChannel * outInfo.numChannels;
  if (sampleCount > 0) {
    for (int i = 0; i < sampleCount; i++) {
      int32_t sample = ctx->samples[i] >> 16;
      outData[writePos + i * 2] = (uint8_t)((sample >> 8) & 0xFF);
      outData[writePos + i * 2 + 1] = (uint8_t)(sample & 0xFF);
    }
  }
  ctx->outSampleRate = outInfo.sampleRate;
  ctx->outNumChannels = outInfo.numChannels;
  ctx->outPts = outInfo.pts / 1000;
  return sampleCount * BYTES_PER_SAMPLE;
}

DECODER_FUNC(void, flushAndGet) {
  DECODER_CONTEXT *ctx = getContext(env, obj);
  MPEGH_DECODER_ERROR result = mpeghdecoder_flushAndGet(ctx->handle);
  if (result != MPEGH_DEC_OK) {
    LOGW("Unable to flush data with return value = %d", result);
  }
}

DECODER_FUNC(jint, getNumChannels) {
  DECODER_CONTEXT *ctx = getContext(env, obj);
  return ctx->outNumChannels;
}

DECODER_FUNC(jint, getSamplerate) {
  DECODER_CONTEXT *ctx = getContext(env, obj);
  return ctx->outSampleRate;
}

DECODER_FUNC(jlong, getPts) {
  DECODER_CONTEXT *ctx = getContext(env, obj);
  return ctx->outPts;
}

DECODER_FUNC(void, flush) {
  DECODER_CONTEXT *ctx = getContext(env, obj);
  MPEGH_DECODER_ERROR result = mpeghdecoder_flush(ctx->handle);
  if (result != MPEGH_DEC_OK) {
    LOGW("Unable to flush data with return value = %d", result);
  }
}
