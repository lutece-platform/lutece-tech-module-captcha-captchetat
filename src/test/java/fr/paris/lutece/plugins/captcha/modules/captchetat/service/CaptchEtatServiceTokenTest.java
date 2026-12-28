/*
 * Copyright (c) 2002-2026, City of Paris
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions
 * are met:
 *
 *  1. Redistributions of source code must retain the above copyright notice
 *     and the following disclaimer.
 *
 *  2. Redistributions in binary form must reproduce the above copyright notice
 *     and the following disclaimer in the documentation and/or other materials
 *     provided with the distribution.
 *
 *  3. Neither the name of 'Mairie de Paris' nor 'Lutece' nor the names of its
 *     contributors may be used to endorse or promote products derived from
 *     this software without specific prior written permission.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
 * AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
 * IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE
 * ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDERS OR CONTRIBUTORS BE
 * LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR
 * CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF
 * SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS
 * INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN
 * CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE)
 * ARISING IN ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN IF ADVISED OF THE
 * POSSIBILITY OF SUCH DAMAGE.
 *
 * License 1.0
 */
package fr.paris.lutece.plugins.captcha.modules.captchetat.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import fr.paris.lutece.plugins.captcha.modules.captchetat.business.CaptchEtatData;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.util.httpaccess.HttpAccessException;

/**
 * The OAuth token of the CaptchEtat API is cached until its expiry. When the API rejects it before (revocation, secret
 * rotation, restart of the API gateway), a new token is requested once instead of keeping the captcha down until the
 * cached expiry.
 */
public class CaptchEtatServiceTokenTest extends LuteceTestCase
{
    private static HttpServer _server;
    private static final AtomicInteger _nTokenRequests = new AtomicInteger( );
    private static final AtomicReference<String> _strValidToken = new AtomicReference<>( "T1" );

    // the API stub and its URLs (system properties, above the Lutece configuration) before the Lutece test context starts
    static
    {
        try
        {
            start( );
        }
        catch( IOException e )
        {
            throw new IllegalStateException( e );
        }
    }

    private static void start( ) throws IOException
    {
        _server = HttpServer.create( new InetSocketAddress( "127.0.0.1", 0 ), 0 );
        _server.createContext( "/token", exchange -> {
            _nTokenRequests.incrementAndGet( );
            send( exchange, 200, "{\"access_token\":\"" + _strValidToken.get( ) + "\",\"token_type\":\"Bearer\",\"expires_in\":3600}" );
        } );
        _server.createContext( "/api/simple-captcha-endpoint", exchange -> {
            if ( !( "Bearer " + _strValidToken.get( ) ).equals( exchange.getRequestHeaders( ).getFirst( "Authorization" ) ) )
            {
                send( exchange, 401, "{\"error\":\"invalid_token\"}" );
                return;
            }
            if ( exchange.getRequestURI( ).getQuery( ).contains( "get=sound" ) )
            {
                send( exchange, 404, "" );
                return;
            }
            send( exchange, 200, "{\"uuid\":\"u-" + _strValidToken.get( ) + "\",\"imageb64\":\"data:image/png;base64,AAAA\"}" );
        } );
        _server.createContext( "/api/valider-captcha", exchange -> {
            boolean bAuthorized = ( "Bearer " + _strValidToken.get( ) ).equals( exchange.getRequestHeaders( ).getFirst( "Authorization" ) );
            send( exchange, bAuthorized ? 200 : 401, bAuthorized ? "true" : "{\"error\":\"invalid_token\"}" );
        } );
        _server.start( );
        String strBase = "http://127.0.0.1:" + _server.getAddress( ).getPort( );
        System.setProperty( "captchetat.api.token.url", strBase + "/token" );
        System.setProperty( "captchetat.api.url", strBase + "/api" );
        System.setProperty( "captchetat.client.id", "id" );
        System.setProperty( "captchetat.client.secret", "secret" );
    }

    @AfterAll
    static void stop( )
    {
        _server.stop( 0 );
    }

    private static void send( HttpExchange exchange, int nStatus, String strBody ) throws IOException
    {
        exchange.getRequestBody( ).readAllBytes( );
        byte [ ] body = strBody.getBytes( StandardCharsets.UTF_8 );
        exchange.getResponseHeaders( ).add( "Content-Type", "application/json" );
        // no keep-alive: the client must not reuse a connection the stub may have closed
        exchange.getResponseHeaders( ).add( "Connection", "close" );
        exchange.sendResponseHeaders( nStatus, body.length == 0 ? -1 : body.length );
        try ( OutputStream out = exchange.getResponseBody( ) )
        {
            out.write( body );
        }
    }

    @Test
    public void testRejectedTokenIsRenewed( )
    {
        CaptchEtatService service = new CaptchEtatService( );
        _strValidToken.set( "T1" );
        assertNotNull( service.generateCaptchaData( ), "first captcha with token T1" );
        int nTokens = _nTokenRequests.get( );

        // the API now rejects T1 (revoked) and the token endpoint gives T2
        _strValidToken.set( "T2" );
        CaptchEtatData data = service.generateCaptchaData( );
        assertNotNull( data, "the captcha must be generated again with a new token" );
        assertEquals( "u-T2", data.getUuid( ) );
        assertEquals( nTokens + 1, _nTokenRequests.get( ), "one new token requested" );

        // validation with a revoked token: renewed as well
        _strValidToken.set( "T3" );
        assertTrue( service.validateApi( "u-T3", "CODE" ), "the validation must be retried with a new token" );
    }

    /**
     * An answer of the token endpoint that can not be read is logged without the token it holds
     */
    @Test
    public void testUnreadableTokenIsNotLogged( )
    {
        String strValidToken = _strValidToken.getAndSet( "T\",\"x\":canarytoken,\"y\":\"" );
        List<String> listMessages = new java.util.concurrent.CopyOnWriteArrayList<>( );
        org.apache.logging.log4j.core.Logger logger = (org.apache.logging.log4j.core.Logger) org.apache.logging.log4j.LogManager.getLogger( CaptchEtatService.class );
        org.apache.logging.log4j.Level level = logger.getLevel( );
        org.apache.logging.log4j.core.appender.AbstractAppender appender = new org.apache.logging.log4j.core.appender.AbstractAppender( "logContent", null, null,
                true, org.apache.logging.log4j.core.config.Property.EMPTY_ARRAY )
        {
            @Override
            public void append( org.apache.logging.log4j.core.LogEvent event )
            {
                listMessages.add( event.getMessage( ).getFormattedMessage( ) );
                for ( Throwable t = event.getThrown( ); t != null; t = t.getCause( ) )
                {
                    listMessages.add( t.toString( ) );
                }
            }
        };
        appender.start( );
        logger.addAppender( appender );
        logger.setLevel( org.apache.logging.log4j.Level.ALL );
        try
        {
            new CaptchEtatService( ).validateApi( "uuid", "code" );
        }
        finally
        {
            logger.removeAppender( appender );
            logger.setLevel( level );
            appender.stop( );
        }
        _strValidToken.set( strValidToken );
        assertTrue( listMessages.stream( ).noneMatch( m -> m.contains( "canary" ) ), listMessages.toString( ) );
        assertTrue( listMessages.stream( ).anyMatch( m -> m.contains( "Unexpected error during CaptchEtat validation: " + HttpAccessException.class.getName( ) ) ), listMessages.toString( ) );
    }
}
