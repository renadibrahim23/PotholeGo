package com.community.template;

import java.util.Map;

public abstract class DocumentGenerator {
    public final String generate(Map<String, Object> data) {
        return header(data) + body(data) + footer(data);
    }

    protected abstract String header(Map<String, Object> data);

    protected abstract String body(Map<String, Object> data);

    protected abstract String footer(Map<String, Object> data);
}
