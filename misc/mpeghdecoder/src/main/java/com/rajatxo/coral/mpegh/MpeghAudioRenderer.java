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
package com.rajatxo.coral.mpegh;

import android.os.Handler;
import androidx.annotation.Nullable;
import androidx.media3.common.C;
import androidx.media3.common.Format;
import androidx.media3.common.MimeTypes;
import androidx.media3.decoder.CryptoConfig;
import androidx.media3.exoplayer.audio.AudioRendererEventListener;
import androidx.media3.exoplayer.audio.AudioSink;
import androidx.media3.exoplayer.audio.DecoderAudioRenderer;
import java.util.Objects;

/** Decodes local MPEG-H (360 Reality Audio) tracks to stereo PCM. */
public final class MpeghAudioRenderer extends DecoderAudioRenderer<MpeghDecoder> {
  private static final String TAG = "MpeghAudioRenderer";
  private static final int NUM_BUFFERS = 16;

  public MpeghAudioRenderer(
      @Nullable Handler eventHandler,
      @Nullable AudioRendererEventListener eventListener,
      AudioSink audioSink) {
    super(eventHandler, eventListener, audioSink);
  }

  @Override
  public String getName() {
    return TAG;
  }

  @Override
  protected int supportsFormatInternal(Format format) {
    if (!MpeghLibrary.isAvailable()) {
      return C.FORMAT_UNSUPPORTED_TYPE;
    }
    if (!Objects.equals(format.sampleMimeType, MimeTypes.AUDIO_MPEGH_MHA1)
        && !Objects.equals(format.sampleMimeType, MimeTypes.AUDIO_MPEGH_MHM1)) {
      return C.FORMAT_UNSUPPORTED_TYPE;
    }
    if (format.cryptoType != C.CRYPTO_TYPE_NONE) {
      return C.FORMAT_UNSUPPORTED_DRM;
    }
    return C.FORMAT_HANDLED;
  }

  @Override
  protected MpeghDecoder createDecoder(Format format, @Nullable CryptoConfig cryptoConfig)
      throws MpeghDecoderException {
    return new MpeghDecoder(format, NUM_BUFFERS, NUM_BUFFERS);
  }

  @Override
  protected Format getOutputFormat(MpeghDecoder decoder) {
    return new Format.Builder()
        .setChannelCount(decoder.getChannelCount())
        .setSampleRate(decoder.getSampleRate())
        .setSampleMimeType(MimeTypes.AUDIO_RAW)
        .setPcmEncoding(C.ENCODING_PCM_16BIT)
        .build();
  }
}
