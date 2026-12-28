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


import androidx.annotation.Nullable;
import androidx.media3.common.Format;
import androidx.media3.common.MimeTypes;
import androidx.media3.common.util.Util;
import androidx.media3.decoder.DecoderInputBuffer;
import androidx.media3.decoder.SimpleDecoder;
import androidx.media3.decoder.SimpleDecoderOutputBuffer;
import java.nio.ByteBuffer;

final class MpeghDecoder
    extends SimpleDecoder<DecoderInputBuffer, SimpleDecoderOutputBuffer, MpeghDecoderException> {

  private static final int DEFAULT_INPUT_BUFFER_SIZE = 2048 * 6;
  private static final int TARGET_LAYOUT_CICP = 2;

  private final ByteBuffer tmpOutputBuffer;
  private MpeghDecoderJni decoder;
  private long outPtsUs;
  private int outChannels;
  private int outSampleRate;

  MpeghDecoder(Format format, int numInputBuffers, int numOutputBuffers)
      throws MpeghDecoderException {
    super(new DecoderInputBuffer[numInputBuffers], new SimpleDecoderOutputBuffer[numOutputBuffers]);
    if (!MpeghLibrary.isAvailable()) {
      throw new MpeghDecoderException("Failed to load decoder native libraries.");
    }

    byte[] configData = new byte[0];
    if (!format.initializationData.isEmpty()
        && MimeTypes.AUDIO_MPEGH_MHA1.equals(format.sampleMimeType)) {
      configData = format.initializationData.get(0);
    }

    decoder = new MpeghDecoderJni();
    decoder.init(TARGET_LAYOUT_CICP, configData, configData.length);

    int initialInputBufferSize =
        format.maxInputSize != Format.NO_VALUE ? format.maxInputSize : DEFAULT_INPUT_BUFFER_SIZE;
    setInitialInputBufferSize(initialInputBufferSize);

    tmpOutputBuffer = ByteBuffer.allocateDirect(3072 * 24 * 6 * 2);
  }

  @Override
  public String getName() {
    return "libmpegh";
  }

  @Override
  protected DecoderInputBuffer createInputBuffer() {
    return new DecoderInputBuffer(DecoderInputBuffer.BUFFER_REPLACEMENT_MODE_DIRECT);
  }

  @Override
  protected SimpleDecoderOutputBuffer createOutputBuffer() {
    return new SimpleDecoderOutputBuffer(this::releaseOutputBuffer);
  }

  @Override
  protected MpeghDecoderException createUnexpectedDecodeException(Throwable error) {
    return new MpeghDecoderException("Unexpected decode error", error);
  }

  @Override
  @Nullable
  protected MpeghDecoderException decode(
      DecoderInputBuffer inputBuffer, SimpleDecoderOutputBuffer outputBuffer, boolean reset) {
    if (reset) {
      try {
        decoder.flush();
      } catch (MpeghDecoderException e) {
        return e;
      }
    }

    ByteBuffer inputData = Util.castNonNull(inputBuffer.data);
    int inputSize = inputData.limit();
    long inputPtsUs = inputBuffer.timeUs;

    try {
      decoder.process(inputData, inputSize, inputPtsUs);
    } catch (MpeghDecoderException e) {
      return e;
    }

    int outputSize;
    int numBytes = 0;
    int cnt = 0;
    tmpOutputBuffer.clear();
    do {
      try {
        outputSize = decoder.getSamples(tmpOutputBuffer, numBytes);
      } catch (MpeghDecoderException e) {
        return e;
      }
      numBytes += outputSize;
      if (cnt == 0 && outputSize > 0) {
        outPtsUs = decoder.getPts();
        outChannels = decoder.getNumChannels();
        outSampleRate = decoder.getSamplerate();
      }
      cnt++;
    } while (outputSize > 0);

    if (numBytes > 0) {
      tmpOutputBuffer.limit(numBytes);
      outputBuffer.clear();
      outputBuffer.init(outPtsUs, numBytes);
      outputBuffer.data.asShortBuffer().put(tmpOutputBuffer.asShortBuffer());
      outputBuffer.data.rewind();
    } else {
      outputBuffer.shouldBeSkipped = true;
    }
    return null;
  }

  @Override
  public void release() {
    super.release();
    if (decoder != null) {
      decoder.destroy();
      decoder = null;
    }
  }

  int getChannelCount() {
    return outChannels;
  }

  int getSampleRate() {
    return outSampleRate;
  }
}
