package com.algolevel.execution.client;

import com.algolevel.execution.dto.PistonExecuteRequest;
import com.algolevel.execution.dto.PistonExecuteResponse;
import com.algolevel.execution.dto.PistonRuntime;
import java.util.List;

public interface PistonClient {

    /**
     * Executes arbitrary code in the sandboxed Piston engine.
     *
     * @param request the execution payload specifying language, code, stdin, and limits
     * @return the execution response with run and compile results
     */
    PistonExecuteResponse execute(PistonExecuteRequest request);

    /**
     * Retrieves the installed language runtimes supported by the Piston instance.
     *
     * @return list of available language runtimes
     */
    List<PistonRuntime> getRuntimes();
}

