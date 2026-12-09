package com.alnmaa.agent;

/** Session capture choice is independent of the device action engine. Optional
 * DSP can improve the input signal, but does not prove speech identity or
 * authorize capture during audible playback. */
enum V4CaptureProfile {
 STANDARD, HEADSET, SPEAKER_TRIAL, ENHANCED_COMMANDS;
 static V4CaptureProfile select(boolean speakerTrial,boolean headset,boolean enhanced){
  if(speakerTrial)return SPEAKER_TRIAL;
  if(headset)return HEADSET;
  return enhanced?ENHANCED_COMMANDS:STANDARD;
 }
 boolean processed(){return this==SPEAKER_TRIAL||this==ENHANCED_COMMANDS;}
 boolean overlapOptIn(){return this==SPEAKER_TRIAL||this==HEADSET;}
 boolean conversationOnly(){return this==SPEAKER_TRIAL;}
 boolean acceptProcessing(boolean aec,boolean noise){
  if(this==SPEAKER_TRIAL)return aec;
  if(this==ENHANCED_COMMANDS)return aec||noise;
  return false;
 }
 String source(boolean aec,boolean noise){
  if(!acceptProcessing(aec,noise))return "";
  return "VOICE_COMMUNICATION"+(aec?"_AEC":"")+(noise?"_NS":"");
 }
}
