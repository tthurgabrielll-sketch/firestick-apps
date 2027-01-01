package br.navegador;

final class UpdatePolicy {
    static final String PACKAGE="br.navegador.voz.recuperado";
    static final String PIN="7fa4d92e0ae6ea5d05cb4e92107d582bf6c81311d6df18c25146fad2fc8a0626";
    static boolean manifest(int code,String hash,String asset,String name,long size,String pkg,String pin){
        return code>0 && hash.matches("[0-9a-f]{64}") && name.matches("[0-9]+(?:\\.[0-9]+){1,3}(?:-[a-z0-9.-]+)?")
            && size>0&&size<=30L*1024*1024&&PACKAGE.equals(pkg)&&PIN.equals(pin)
            && asset.equals("central-ao-vivo-"+code+"/Ao-Vivo-"+code+".apk");
    }
}
