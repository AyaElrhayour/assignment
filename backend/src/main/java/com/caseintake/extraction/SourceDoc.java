package com.caseintake.extraction;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

public record SourceDoc(String id, Optional<Path> txt, List<Path> others) {}
