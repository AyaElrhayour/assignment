package com.caseintake;

import com.caseintake.extraction.PipelineCommand;
import java.util.Arrays;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class CaseIntakeApplication {
    public static void main(String[] args) {
        if (isPipeline(args)) {
            System.exit(PipelineCommand.run(Arrays.copyOfRange(args, 1, args.length), System.out, System.err));
        }
        SpringApplication.run(CaseIntakeApplication.class, args);
    }

    static boolean isPipeline(String[] args) {
        return args.length > 0 && args[0].equals("pipeline");
    }
}
