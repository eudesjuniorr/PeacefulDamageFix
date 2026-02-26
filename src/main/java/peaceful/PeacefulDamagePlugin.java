package peaceful;

import java.util.Map;

public class PeacefulDamagePlugin implements cpw.mods.fml.relauncher.IFMLLoadingPlugin {
    @Override public String[] getASMTransformerClass() {
        return new String[]{"peaceful.PeacefulDamageTransformer"};
    }
    @Override public String getModContainerClass() { return null; }
    @Override public String getSetupClass() { return null; }
    @Override public void injectData(Map<String, Object> data) {}
    @Override public String getAccessTransformerClass() { return null; }
}
