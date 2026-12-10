package com.virtualapplications.play;

// Must mirror the native Bootable structure used by Play!'s JNI bindings.
public class Bootable {
    String path;
    String discId;
    public String title;
    String coverUrl;
    int lastBootedTime;
    public String overview;
}
