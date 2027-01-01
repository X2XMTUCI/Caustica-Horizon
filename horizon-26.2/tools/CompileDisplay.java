import static org.lwjgl.util.shaderc.Shaderc.*;
import java.nio.file.*;
public class CompileDisplay {
 public static void main(String[] args) throws Exception {
   long compiler=shaderc_compiler_initialize(), opts=shaderc_compile_options_initialize();
   shaderc_compile_options_set_target_env(opts,shaderc_target_env_vulkan,shaderc_env_version_vulkan_1_2);
   shaderc_compile_options_set_optimization_level(opts,shaderc_optimization_level_performance);
   long result=shaderc_compile_into_spv(compiler,Files.readString(Path.of(args[0])),shaderc_compute_shader,"display.comp","main",opts);
   try {
    if(shaderc_result_get_compilation_status(result)!=shaderc_compilation_status_success)throw new IllegalStateException(shaderc_result_get_error_message(result));
    var bin=shaderc_result_get_bytes(result);
    byte[] data=new byte[bin.remaining()];bin.get(data);Files.write(Path.of(args[1]),data);
    System.out.println("SPIR-V "+data.length+" bytes");
   } finally {shaderc_result_release(result);shaderc_compile_options_release(opts);shaderc_compiler_release(compiler);}
 }
}
