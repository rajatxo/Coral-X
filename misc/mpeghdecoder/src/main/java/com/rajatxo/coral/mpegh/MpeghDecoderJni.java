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

import java.nio.ByteBuffer;

final class MpeghDecoderJni {
  private long decoderHandle;

  MpeghDecoderJni() {}

  native void init(int cicpIndex, byte[] mhaConfig, int mhaConfigLength)
      throws MpeghDecoderException;

  native void destroy();

  native void process(ByteBuffer inputBuffer, int inputLength, long timestampUs)
      throws MpeghDecoderException;

  native int getSamples(ByteBuffer buffer, int writePos) throws MpeghDecoderException;

  native void flushAndGet() throws MpeghDecoderException;

  native int getNumChannels();

  native int getSamplerate();

  native long getPts();

  native void flush() throws MpeghDecoderException;
}
