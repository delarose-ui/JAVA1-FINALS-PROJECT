package com.iacademy.cstimer.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Body for creating or renaming a session. Callers can set only the name, never the owner or the id. */
public class SessionRequest {
    @NotBlank @Size(max = 50)
    private String name;

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
}
