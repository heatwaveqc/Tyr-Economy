package io.github.heatwaveqc.tmm.economy;

import com.google.gson.Gson;
import org.junit.jupiter.api.Test;
import org.junit.platform.engine.support.descriptor.MethodSource;
import org.junit.platform.engine.discovery.ClassNameFilter;
import org.junit.platform.engine.discovery.DiscoverySelectors;
import org.junit.platform.launcher.EngineFilter;
import org.junit.platform.launcher.core.LauncherDiscoveryRequestBuilder;
import org.junit.platform.launcher.core.LauncherFactory;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.TreeSet;
import java.util.stream.Collectors;
import static org.junit.jupiter.api.Assertions.*;

/** Full compiled Jupiter discovery, independent of Gradle test selection. */
class TestExecutionInventoryTest {
    @Test void recordAllCompiledJupiterTestIdentities() throws Exception {
        var roots=Arrays.stream(System.getProperty("tyr.economy.test.classes").split(java.util.regex.Pattern.quote(File.pathSeparator)))
            .map(Path::of).filter(Files::isDirectory).collect(Collectors.toSet());
        assertFalse(roots.isEmpty(),"Missing compiled test roots");
        var request=LauncherDiscoveryRequestBuilder.request()
            .selectors(DiscoverySelectors.selectClasspathRoots(roots))
            .filters(EngineFilter.includeEngines("junit-jupiter"), ClassNameFilter.includeClassNamePatterns(".*"))
            .build();
        var plan=LauncherFactory.create().discover(request);
        var ids=new TreeSet<String>();
        for(var root:plan.getRoots())for(var entry:plan.getDescendants(root)){
            var source=entry.getSource().orElse(null);
            if(source instanceof MethodSource method){
                assertTrue(entry.isTest(),"Unsupported dynamic test discovery: "+entry.getUniqueId());
                // Ordinary single-invocation tests can receive injected arguments.
                // Test templates/factories are containers and remain rejected above.
                var parameterTypes=Arrays.stream(method.getJavaMethod().getParameterTypes())
                    .map(Class::getSimpleName).toList();
                assertTrue(parameterTypes.stream().allMatch(t -> t.matches("[\\w$]+")),"Unsupported report parameter type: "+entry.getUniqueId());
                var signature=parameterTypes.isEmpty()?"":"("+String.join(",",parameterTypes)+")";
                assertTrue(ids.add(method.getClassName()+"#"+method.getMethodName()+signature),"Duplicate test identity: "+entry.getUniqueId());
            }else assertFalse(entry.isTest(),"Unsupported test source: "+entry.getUniqueId());
        }
        assertTrue(ids.contains(getClass().getName()+"#recordAllCompiledJupiterTestIdentities"),"Inventory must discover itself");
        var receipt=Path.of(System.getProperty("tyr.economy.test.inventory"));
        Files.createDirectories(receipt.getParent());
        Files.writeString(receipt,new Gson().toJson(ids)+"\n");
    }
}
