package br.com.henri.contacorrida;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Extração aproximada, feita no aparelho, do texto visível das ofertas de corrida. */
final class OfferDetails {
    static final class Leg {
        final String minutes;
        final String kilometres;
        final String address;
        Leg(String m,String k,String a){minutes=m;kilometres=k;address=a;}
    }
    final String app;
    final String packageName;
    final String raw;
    final String fare;
    final String perKm;
    final String perHour;
    final String rating;
    final String tripCount;
    final String totalTime;
    final String totalDistance;
    final String product;
    final String bonus;
    final String passengerTag;
    final Leg pickup;
    final Leg ride;
    final String offerBaseKey;
    final int completeness;

    private OfferDetails(String app,String packageName,String raw,String fare,String perKm,String perHour,String rating,String tripCount,String totalTime,String totalDistance,String product,String bonus,String passengerTag,Leg pickup,Leg ride,String baseKey){
        this.app=app;this.packageName=packageName;this.raw=raw;this.fare=fare;this.perKm=perKm;this.perHour=perHour;this.rating=rating;this.tripCount=tripCount;this.totalTime=totalTime;this.totalDistance=totalDistance;this.product=product;this.bonus=bonus;this.passengerTag=passengerTag;this.pickup=pickup;this.ride=ride;this.offerBaseKey=baseKey;
        int n=0;for(String s:new String[]{fare,perKm,perHour,rating,tripCount,totalTime,totalDistance,product,bonus,passengerTag})if(!s.isEmpty())n++;if(!pickup.minutes.isEmpty())n+=2;if(!ride.minutes.isEmpty())n+=2;completeness=n;
    }

    static OfferDetails parse(String source,String packageName){
        String raw=source==null?"":source.replace('\u00a0',' ').replace('\u202f',' ');
        String flat=raw.replace('\n',' ');
        String app="com.app99.driver".equals(packageName)?"99 Motorista":"br.com.henri.temporeal".equals(packageName)?"Tempo Real (teste)":"Uber Driver";
        List<String> fareCandidates=currencyCandidates(raw);
        String fare="";
        String perKm=match("(?is)R\\s*\\$\\s*/\\s*km\\s*([0-9]+(?:[,.][0-9]+)?)",flat,1);
        if(perKm.isEmpty())perKm=match("(?is)R\\s*\\$\\s*([0-9]+(?:[,.][0-9]+)?)\\s*/\\s*km",flat,1);
        boolean explicitPerKm=!perKm.isEmpty();
        String perHour=match("(?is)R\\s*\\$\\s*/\\s*(?:hora|h|hr)\\s*([0-9]+(?:[,.][0-9]+)?)",flat,1);
        String rating=match("(?is)(?:nota|avalia[cç][aã]o(?:\\s+do\\s+passageiro)?)\\s*[:]?\\s*([0-5][,.][0-9]{1,2})",flat,1);
        String tripCount=match("(?i)([0-9]{1,6})\\s*corridas",flat,1);
        // Os cartões de oferta do Uber e do 99 costumam mostrar a avaliação do passageiro
        // com uma estrela seguida de "4,91 (192)", sem o rótulo "Nota".
        if(rating.isEmpty())rating=match("(?is)([0-5][,.][0-9]{2})\\s*\\(\\s*[0-9]{1,6}\\s*\\)",flat,1);
        if(rating.isEmpty())rating=match("(?is)([0-5][,.][0-9]{2})\\s*[•·|]\\s*[0-9]{1,6}\\s*corridas",flat,1);
        if(rating.isEmpty())rating=match("(?is)(?:★|☆|\\bstar\\b|\\bestrela\\b)\\s*([0-5][,.][0-9]{1,2})",flat,1);
        if(rating.isEmpty())rating=match("(?is)([0-5][,.][0-9]{1,2})\\s*(?:★|☆|\\bestrelas?\\b)",flat,1);
        if(tripCount.isEmpty())tripCount=match("(?is)[0-5][,.][0-9]{2}\\s*\\(\\s*([0-9]{1,6})\\s*\\)",flat,1);
        String bonus=match("(?is)(?:R\\s*\\$\\s*[0-9]+(?:[,.][0-9]{2})?[^\\n]{0,55}(?:din[aâ]mica|b[oô]nus|adicional|embarque\\s+distante|taxa\\s+de\\s+parada)|(?:din[aâ]mica|b[oô]nus|adicional|embarque\\s+distante|taxa\\s+de\\s+parada)[^\\n]{0,55}R\\s*\\$\\s*[0-9]+(?:[,.][0-9]{2})?)",raw,0);
        String product=firstPresent(flat,new String[]{"Dinheiro","Pix","Cartão","Cartao","Dinheiro","Prioritário","Prioritario","UberX","99Pop","99Pop+","Pop","Comfort","Black"});
        if(flat.toLowerCase(Locale.ROOT).contains("priorit"))product=join(product,"Prioritário");
        String passengerTag=flat.toLowerCase(Locale.ROOT).contains("perfil premium")?"Perfil Premium":"";

        List<String> lines=new ArrayList<>();for(String line:raw.split("\\r?\\n")){String x=line.trim();if(!x.isEmpty())lines.add(x);}
        Pattern legPattern=Pattern.compile("(?i)([0-9]{1,2})\\s*min(?:uto|utos)?\\s*[\\(\\[]?\\s*([0-9]+(?:[,.][0-9]+)?)\\s*(km|m)\\b");
        List<Integer> legLines=new ArrayList<>();List<Matcher> legMatches=new ArrayList<>();
        for(int i=0;i<lines.size();i++){Matcher m=legPattern.matcher(lines.get(i));if(m.find()){legLines.add(i);legMatches.add(m);}}
        String totalMin="",totalKm="";Leg pickup=new Leg("","","");Leg ride=new Leg("","","");
        if(!legMatches.isEmpty()){
            double mins=0,kms=0;for(Matcher m:legMatches){mins+=number(m.group(1));double distance=number(m.group(2));kms+=m.group(3).equalsIgnoreCase("m")?distance/1000.0:distance;}
            totalMin=String.valueOf((int)mins);totalKm=decimal(kms);
            int limit=Math.min(2,legMatches.size());
            for(int x=0;x<limit;x++){
                Matcher m=legMatches.get(x);int idx=legLines.get(x);int end=x+1<limit?legLines.get(x+1):Math.min(lines.size(),idx+4);
                StringBuilder addr=new StringBuilder();for(int j=idx+1;j<end;j++){String candidate=lines.get(j);if(candidate.matches("(?i).*R\\s*\\$.*")||candidate.matches("(?i).*\\b\\d{1,2}\\s*min.*\\b\\d+(?:[,.]\\d+)?\\s*(?:km|m).*"))continue;if(addr.length()>0)addr.append(' ');addr.append(candidate);}
                double legKm=number(m.group(2));if(m.group(3).equalsIgnoreCase("m"))legKm/=1000.0;
                Leg leg=new Leg(m.group(1),decimal(legKm),addr.toString().trim());if(x==0)pickup=leg;else ride=leg;
            }
        }
        if(totalMin.isEmpty()){
            String h=match("(?i)([0-9]{1,2})\\s*h\\s*([0-9]{1,2})\\s*m",flat,0);
            if(!h.isEmpty()){int h1=(int)number(match("(?i)([0-9]{1,2})\\s*h",h,1));int m1=(int)number(match("(?i)h\\s*([0-9]{1,2})\\s*m",h,1));totalMin=String.valueOf(h1*60+m1);}
            else totalMin=match("(?i)([0-9]{1,3})\\s*min(?:uto|utos)?",flat,1);
        }
        if(totalKm.isEmpty())totalKm=match("(?i)([0-9]+(?:[,.][0-9]+)?)\\s*km",flat,1);
        // O reconhecimento da tela inteira pode encontrar totais da carteira, saldos ou
        // avisos de outro aplicativo antes do preço da corrida. Se o cartão também mostrar
        // R$/km e distância, escolhe-se o valor em dinheiro compatível com essas medidas.
        if(explicitPerKm&&!totalKm.isEmpty()&&!fareCandidates.isEmpty()){
            double expected=number(perKm)*number(totalKm);
            if(expected>0){String best="";double bestError=Double.MAX_VALUE;for(String candidate:fareCandidates){double amount=number(candidate);if(amount<=0)continue;double error=Math.abs(amount-expected)/expected;if(error<bestError){bestError=error;best=candidate;}}if(bestError<=0.25)fare=best;}
        }
        if(fare.isEmpty())fare=contextualFare(raw,fareCandidates);
        // No cartão de oferta do 99, o reconhecimento às vezes encontra o valor e o R$/km,
        // mas só uma parte do trajeto. A conferência da distância não consegue validar o
        // preço, e a análise de contexto pode não encontrar rótulos próximos.
        // Como esta entrada já foi isolada por bestOfferBlock, prioriza-se o maior valor
        // monetário que não seja uma métrica apenas quando os sinais do cartão forem claros.
        if(fare.isEmpty()&&"com.app99.driver".equals(packageName)&&!fareCandidates.isEmpty()){
            boolean acceptCue=flat.toLowerCase(Locale.ROOT).contains("escolher")||flat.toLowerCase(Locale.ROOT).contains("aceitar");
            // O reconhecimento da tela inteira do 99 pode incluir o saldo do motorista e
            // valores de métricas. Só usa um valor sem rótulo quando resta exatamente um
            // valor monetário e há uma ação de oferta e uma parte do trajeto visíveis.
            if(acceptCue&&legMatches.size()>=1&&fareCandidates.size()==1)fare=fareCandidates.get(0);
        }
        if("com.app99.driver".equals(packageName)&&explicitPerKm&&!totalKm.isEmpty()){
            double expected=number(perKm)*number(totalKm);
            if(expected>0&&!fareCandidates.isEmpty()){
                String closest="";double closestError=Double.MAX_VALUE;
                for(String candidate:fareCandidates){double error=Math.abs(number(candidate)-expected)/expected;if(error<closestError){closestError=error;closest=candidate;}}
                // Confere com o R$/km do próprio cartão e a distância do trajeto para que
                // o reconhecimento não interprete outro valor da tela como preço da corrida.
                if(closestError<=0.40)fare=closest;
                else if(!fare.isEmpty()&&Math.abs(number(fare)-expected)/expected>0.40)fare="";
            }
        }
        // O reconhecimento pode juntar números de rótulos diferentes (por exemplo, R$ 6,90,
        // R$/km e distância do trajeto) e formar um valor enorme. Nunca exiba nem salve
        // esses valores impossíveis como se fossem uma oferta real.
        if(!fare.isEmpty()&&number(fare)>500.0)fare="";
        if(!perKm.isEmpty()&&number(perKm)>50.0)perKm="";
        if(!perHour.isEmpty()&&number(perHour)>1000.0)perHour="";
        if(!totalKm.isEmpty()&&number(totalKm)>500.0)totalKm="";
        if(!totalMin.isEmpty()&&number(totalMin)>1440.0)totalMin="";
        // Os exemplos do histórico do GigU calculam as duas tarifas usando a oferta completa:
        // preço dividido pela soma da distância ou do tempo até a coleta e durante a corrida.
        // Recalcula as métricas legíveis do cartão com esses totais em vez de confiar numa
        // tarifa arredondada ou lida incorretamente; mantém a tarifa exibida só quando os
        // totais não estiverem disponíveis para o reconhecimento.
        if(!fare.isEmpty()&&!totalKm.isEmpty()){double k=number(totalKm);if(k>0)perKm=decimal(number(fare)/k);}
        if(!fare.isEmpty()&&!totalMin.isEmpty()){double m=number(totalMin);if(m>0)perHour=decimal(number(fare)*60/m);}
        String base=fare.isEmpty()?"":app+"|"+fare;
        return new OfferDetails(app,packageName,raw,fare,perKm,perHour,rating,tripCount,totalMin,totalKm,product,bonus,passengerTag,pickup,ride,base);
    }
    private static String match(String regex,String input,int group){Matcher m=Pattern.compile(regex).matcher(input);return m.find()?m.group(group).trim():"";}
    private static List<String> currencyCandidates(String raw){List<String> out=new ArrayList<>();Pattern p=Pattern.compile("(?i)R\\s*\\$\\s*([0-9]{1,3}(?:\\.[0-9]{3})*[,.][0-9]{2}|[0-9]+(?:[,.][0-9]{2})?)");Matcher m=p.matcher(raw);while(m.find()){int lineEnd=raw.indexOf('\n',m.end());if(lineEnd<0)lineEnd=raw.length();int end=Math.min(lineEnd,m.end()+72);String after=raw.substring(m.end(),end).replaceAll("[\\t\\r ]+"," ").trim().toLowerCase(Locale.ROOT);if(after.matches("^/\\s*(?:km|h|hr|hora).*"))continue;if(after.matches("(?s)^.{0,55}(?:embarque\\s+distante|din[aâ]mica|b[oô]nus|adicional|taxa\\s+de\\s+parada|tarifa\\s+base).*"))continue;String candidate=m.group(1);if(!out.contains(candidate))out.add(candidate);}return out;}
    private static String contextualFare(String raw,List<String> candidates){
        String[] lines=raw.split("\\r?\\n");String best="";int bestScore=0;
        Pattern money=Pattern.compile("(?i)R\\s*\\$\\s*([0-9]{1,3}(?:\\.[0-9]{3})*[,.][0-9]{2}|[0-9]+(?:[,.][0-9]{2})?)");
        for(int i=0;i<lines.length;i++){
            Matcher m=money.matcher(lines[i]);if(!m.find())continue;String candidate=m.group(1);if(!candidates.contains(candidate))continue;
            String after=lines[i].substring(m.end()).trim().toLowerCase(Locale.ROOT);if(after.matches("^/\\s*(?:km|h|hr|hora).*"))continue;
            int score=0;
            for(int j=Math.max(0,i-2);j<=Math.min(lines.length-1,i+2);j++){
                String nearby=lines[j].toLowerCase(Locale.ROOT);int weight=j==i?3:(Math.abs(j-i)==1?2:1);
                if(nearby.matches(".*(?:uberx|99pop|99 moto|99plus|pop|taxi|comfort|black|priorit[aá]rio|exclusivo|dinheiro|pix|cart[aã]o|viagem|embarque|destino|aceitar|nota|corridas|perfil premium).*"))score+=weight;
                if(nearby.matches(".*(?:saldo|carteira|ganhos|hist[oó]rico|meta semanal|r\\$\\s*/\\s*km|r\\$\\s*/\\s*hora).*"))score-=weight*2;
            }
            if(score>bestScore){bestScore=score;best=candidate;}
        }
        return bestScore>=2?best:"";
    }
    private static String firstPresent(String input,String[] candidates){String low=input.toLowerCase(Locale.ROOT);for(String c:candidates)if(low.contains(c.toLowerCase(Locale.ROOT)))return c;return "";}
    private static String join(String a,String b){return a.isEmpty()?b:a.toLowerCase(Locale.ROOT).contains(b.toLowerCase(Locale.ROOT))?a:a+" · "+b;}
    private static double number(String s){try{String n=s.trim();if(n.contains(","))n=n.replace(".","").replace(",",".");return Double.parseDouble(n);}catch(Exception ignored){return 0;}}
    private static String decimal(double d){return String.format(Locale.US,"%.2f",d).replace('.',',');}
}
