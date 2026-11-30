<?php
declare(strict_types=1);
use Mucho\NewgroundsDirect\{AudioPortal,DirectApi};
require __DIR__.'/../src/AudioPortal.php';
require __DIR__.'/../src/DirectApi.php';
header('Content-Type: application/json; charset=utf-8');
header('Cache-Control: no-store');
header('X-Content-Type-Options: nosniff');
if(($_SERVER['REQUEST_METHOD']??'GET')!=='GET'){
    header('Allow: GET');http_response_code(405);echo '{"version":2,"error":"method_not_allowed"}';exit;
}
try{
    $cache=getenv('MUCHO_NG_DIRECT_CACHE_DIR')?:dirname(__DIR__).'/private-cache';
    [$status,$body]=(new DirectApi(new AudioPortal(),$cache))->handle($_GET);
}catch(Throwable $e){
    error_log('[MuchoNewgroundsDirect] '.$e->getMessage());
    $status=503;$body=['version'=>2,'error'=>'service_unavailable'];
}
http_response_code($status);
echo json_encode($body,JSON_UNESCAPED_SLASHES|JSON_UNESCAPED_UNICODE|JSON_INVALID_UTF8_SUBSTITUTE),"\n";
